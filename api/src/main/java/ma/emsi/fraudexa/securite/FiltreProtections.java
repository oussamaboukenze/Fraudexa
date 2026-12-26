package ma.emsi.fraudexa.securite;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Défenses HTTP transverses, sans Spring Security :
 * en-têtes de sécurité, plafond de taille du corps JSON et limitation de débit des écritures.
 * Aucun corps de requête n'est journalisé ici.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FiltreProtections extends OncePerRequestFilter {
    private static final String CSP = "default-src 'self'; script-src 'self'; style-src 'self'; "
            + "img-src 'self' data:; font-src 'self'; connect-src 'self'; object-src 'none'; "
            + "base-uri 'none'; frame-ancestors 'none'; form-action 'self'";
    private static final long FENETRE_MILLIS = 60_000L;

    private final int tailleMaxCorps;
    private final int maxAnalysesParMinute;
    private final int maxAvisParMinute;
    private final ConcurrentHashMap<String, Fenetre> fenetres = new ConcurrentHashMap<>();

    public FiltreProtections(@Value("${fraudexa.limites.corps-octets:16384}") int tailleMaxCorps,
                             @Value("${fraudexa.limites.analyses-par-minute:30}") int maxAnalysesParMinute,
                             @Value("${fraudexa.limites.avis-par-minute:60}") int maxAvisParMinute) {
        this.tailleMaxCorps = tailleMaxCorps;
        this.maxAnalysesParMinute = maxAnalysesParMinute;
        this.maxAvisParMinute = maxAvisParMinute;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        ajouterEntetes(response);
        String chemin = request.getRequestURI().substring(request.getContextPath().length());
        if (chemin.startsWith("/api/")) {
            response.setHeader("Cache-Control", "no-store");
        }

        String methode = request.getMethod();
        if ("POST".equals(methode) && chemin.equals("/api/analyses")) {
            if (!autoriser("analyses:" + request.getRemoteAddr(), maxAnalysesParMinute)) {
                ecrireProbleme(response, 429, "Trop de requêtes",
                        "Trop de requêtes. Réessayez dans quelques instants.", "60");
                return;
            }
        } else if ("PUT".equals(methode) && chemin.matches("/api/analyses/[^/]+/avis")) {
            if (!autoriser("avis:" + request.getRemoteAddr(), maxAvisParMinute)) {
                ecrireProbleme(response, 429, "Trop de requêtes",
                        "Trop de requêtes. Réessayez dans quelques instants.", "60");
                return;
            }
        }

        if (("POST".equals(methode) || "PUT".equals(methode)) && chemin.startsWith("/api/")) {
            if (request.getContentLengthLong() > tailleMaxCorps) {
                ecrireProbleme(response, 413, "Requête trop volumineuse",
                        "Le corps de la requête dépasse la taille maximale autorisée.", null);
                return;
            }
            byte[] corps = lireAuPlus(request.getInputStream(), tailleMaxCorps);
            if (corps == null) {
                ecrireProbleme(response, 413, "Requête trop volumineuse",
                        "Le corps de la requête dépasse la taille maximale autorisée.", null);
                return;
            }
            chain.doFilter(new RequeteCorpsCache(request, corps), response);
            return;
        }
        chain.doFilter(request, response);
    }

    private void ajouterEntetes(HttpServletResponse response) {
        response.setHeader("Content-Security-Policy", CSP);
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=()");
        response.setHeader("Cross-Origin-Opener-Policy", "same-origin");
        response.setHeader("Cross-Origin-Resource-Policy", "same-origin");
    }

    private byte[] lireAuPlus(InputStream flux, int maximum) throws IOException {
        try (flux) {
            var memoire = new ByteArrayOutputStream();
            byte[] bloc = new byte[4096];
            int lu;
            while ((lu = flux.read(bloc)) != -1) {
                if (memoire.size() + lu > maximum) {
                    return null;
                }
                memoire.write(bloc, 0, lu);
            }
            return memoire.toByteArray();
        }
    }

    private boolean autoriser(String cle, int maximum) {
        if (maximum <= 0) {
            return true; // Limite désactivée par configuration.
        }
        long maintenant = System.currentTimeMillis();
        if (fenetres.size() > 10_000) {
            fenetres.entrySet().removeIf(entree -> maintenant - entree.getValue().debut >= FENETRE_MILLIS);
        }
        Fenetre fenetre = fenetres.computeIfAbsent(cle, ignore -> new Fenetre(maintenant));
        synchronized (fenetre) {
            if (maintenant - fenetre.debut >= FENETRE_MILLIS) {
                fenetre.debut = maintenant;
                fenetre.compte = 0;
            }
            if (fenetre.compte >= maximum) {
                return false;
            }
            fenetre.compte++;
            return true;
        }
    }

    private void ecrireProbleme(HttpServletResponse response, int statut, String titre, String detail,
                                String retryAfter) throws IOException {
        response.setStatus(statut);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        if (retryAfter != null) {
            response.setHeader("Retry-After", retryAfter);
        }
        // Message fixe : aucune donnée reçue n'est recopiée.
        response.getWriter().write("{\"title\":\"" + titre + "\",\"status\":" + statut
                + ",\"detail\":\"" + detail + "\"}");
    }

    private static final class Fenetre {
        private volatile long debut;
        private volatile int compte;

        private Fenetre(long debut) {
            this.debut = debut;
        }
    }

    /** Restitue au contrôleur le corps déjà lu, plafonné, sans relire le flux d'origine. */
    private static final class RequeteCorpsCache extends HttpServletRequestWrapper {
        private final byte[] corps;

        private RequeteCorpsCache(HttpServletRequest request, byte[] corps) {
            super(request);
            this.corps = corps;
        }

        @Override
        public ServletInputStream getInputStream() {
            var flux = new ByteArrayInputStream(corps);
            return new ServletInputStream() {
                @Override
                public int read() {
                    return flux.read();
                }

                @Override
                public int read(byte[] tampon, int offset, int longueur) {
                    return flux.read(tampon, offset, longueur);
                }

                @Override
                public boolean isFinished() {
                    return flux.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException();
                }
            };
        }

        @Override
        public BufferedReader getReader() throws IOException {
            String encodage = getCharacterEncoding();
            Charset charset = encodage == null ? StandardCharsets.UTF_8 : Charset.forName(encodage);
            return new BufferedReader(new InputStreamReader(getInputStream(), charset));
        }

        @Override
        public int getContentLength() {
            return corps.length;
        }

        @Override
        public long getContentLengthLong() {
            return corps.length;
        }
    }
}
