# Fraudexa

Projet étudiant d'analyse de messages suspects en français, arabe et darija
(alphabet arabe et lettres/chiffres latins). L'objectif est de produire un score
explicable, des raisons et un conseil, avec du code simple à présenter à l'oral.

**Fraudexa donne un avis, pas une garantie. Ne communiquez jamais un code ou un mot de passe.**

## État : jalon 1

Ce jalon contient Spring Boot, sept règles, `POST /api/analyses` en mode `DEGRADE`
et `GET /actuator/health`. Aucun message ni résultat n'est enregistré : l'identifiant
UUID est renvoyé dans la réponse mais n'est pas encore consultable.

Les jalons suivants, à démarrer après validation, sont :

1. **Réalisé dans ce jalon :** API et règles.
2. Page web française, accessible et adaptée au mobile.
3. PostgreSQL / H2 local, migrations, consultation, avis et statistiques.
4. Service Python, données synthétiques, entraînement, évaluation et mode `COMPLET`.
5. Documentation finale et vérification des deux services.

Il n'y a donc pas encore de base de données, de service Python ou de page à ouvrir
à la racine du serveur. Les tests des avis, des statistiques, de la base et du
repli après panne du modèle appartiennent aux jalons correspondants.

## Prérequis et versions

- JDK **21**, avec `java` et `javac`.
- Spring Boot **4.2.1**, version stable vérifiée dans les
  [métadonnées Maven Central](https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml)
  le 25 décembre 2026. Voir aussi les
  [prérequis officiels Spring Boot](https://docs.spring.io/spring-boot/system-requirements.html).
- Maven **3.10.3**, fixé par le Maven Wrapper fourni (`mvnw.cmd` / `mvnw`).
  Aucune installation globale de Maven n'est nécessaire. Le premier lancement
  télécharge Maven et les dépendances : une connexion Internet est nécessaire.

Sur la machine utilisée pour ce jalon, le JDK 21 existe déjà dans
`C:\Users\PC\.jdks\jbr-21.0.11`. Le Java présent par défaut dans le `PATH` peut être
différent. Les commandes ci-dessous sélectionnent Java 21 pour la session seulement.

## Démarrer sous Windows (PowerShell)

```powershell
Set-Location C:\Users\PC\Documents\Fraudexa\api
$env:JAVA_HOME = 'C:\Users\PC\.jdks\jbr-21.0.11'
& "$env:JAVA_HOME\bin\java.exe" -version
.\mvnw.cmd -B -ntp verify
.\mvnw.cmd spring-boot:run
```

Sur une autre machine, remplacer `JAVA_HOME` par le chemin de son JDK 21.
Arrêter le serveur avec `Ctrl+C`.

Si le téléchargement du wrapper est indisponible mais Maven est déjà installé,
utiliser `mvn -B -ntp verify` puis `mvn spring-boot:run` dans `api/`.
Sur cette machine, Maven est aussi fourni par IntelliJ :

```powershell
& 'C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.4\plugins\maven-plugin\lib\maven3\bin\mvn.cmd' -B -ntp verify
```

## Démarrer sous Linux / macOS

```bash
cd Fraudexa/api
export JAVA_HOME=/chemin/vers/jdk-21
export PATH="$JAVA_HOME/bin:$PATH"
java -version
./mvnw -B -ntp verify
./mvnw spring-boot:run
```

Sur macOS, si le JDK 21 est installé, on peut définir son chemin avec
`export JAVA_HOME=$(/usr/libexec/java_home -v 21)`.

Après `verify`, on peut aussi démarrer le JAR :

```bash
java -jar target/fraudexa-0.1.0-SNAPSHOT.jar
```

Sous PowerShell, utiliser explicitement le Java sélectionné :

```powershell
& "$env:JAVA_HOME\bin\java.exe" -jar target/fraudexa-0.1.0-SNAPSHOT.jar
```

## Configuration

Le serveur écoute par défaut sur `http://127.0.0.1:8080`. Les paramètres de
déploiement se lisent dans les variables d'environnement :

| Variable | Valeur locale par défaut | Rôle |
| --- | --- | --- |
| `SERVER_ADDRESS` | `127.0.0.1` | Adresse d'écoute locale |
| `SERVER_PORT` | `8080` | Port HTTP |

`.env.example` documente ces variables. **Spring ne charge pas automatiquement les
fichiers `.env`.** Définir les variables dans le terminal avant le démarrage :

```powershell
$env:SERVER_PORT = '8081'
```

```bash
export SERVER_PORT=8081
```

Ne pas activer la journalisation des corps HTTP dans Spring, un débogueur ou un
proxy. Les réglages fournis masquent les détails de validation et désactivent les
journaux d'accès Tomcat. Aucun secret n'est nécessaire pour ce jalon.

## API

### Analyser un message

`POST /api/analyses`, avec `Content-Type: application/json` :

```json
{"message":"3afak khless lghrama dyalk lyoum f had lien : http://amende-maroc.example"}
```

Le champ est obligatoire, doit être une chaîne non blanche de 1 à 1000 unités
UTF-16 (la même mesure que `String.length` en Java et JavaScript). Un emoji hors
du plan multilingue de base compte donc pour deux. Les espaces Unicode seuls et
les caractères de formatage invisibles seuls sont refusés. Les propriétés JSON
inconnues et les conversions implicites de nombres en texte sont refusées.

Exemple PowerShell, dans un deuxième terminal :

```powershell
$corps = @{ message = '3afak khless lghrama dyalk lyoum f had lien : http://amende-maroc.example' } | ConvertTo-Json
Invoke-RestMethod -Uri http://127.0.0.1:8080/api/analyses -Method Post `
  -ContentType 'application/json; charset=utf-8' -Body ([System.Text.Encoding]::UTF8.GetBytes($corps))
Invoke-RestMethod http://127.0.0.1:8080/actuator/health
```

Exemple Linux / macOS :

```bash
curl -sS http://127.0.0.1:8080/api/analyses \
  -H 'Content-Type: application/json' \
  -d '{"message":"3afak khless lghrama dyalk lyoum f had lien : http://amende-maroc.example"}'
curl -sS http://127.0.0.1:8080/actuator/health
```

Réponse attendue, avec un UUID différent à chaque appel :

```json
{
  "id": "a0f074a9-4144-40de-9398-547e46ef1621",
  "score": 60,
  "niveau": "ELEVE",
  "signaux": [
    "Présence d'un lien.",
    "Demande de paiement.",
    "Incitation à agir dans l'urgence."
  ],
  "conseil": "Risque élevé : ne répondez pas, ne payez pas et ne cliquez pas sur les liens. Contactez l'organisme par un canal officiel. Ne communiquez jamais un code ou un mot de passe.",
  "mode": "DEGRADE",
  "versionModele": null
}
```

Dans ce jalon, `DEGRADE` signifie que seules les règles sont disponibles ; aucun
appel au modèle n'est tenté. Le code HTTP est `200` pour une analyse valide.

### Erreurs et santé

Les erreurs sont des Problem Details RFC 9457 en français, avec le type de
contenu `application/problem+json`, sans message soumis ni trace technique.
Une entrée invalide donne `400`, une route inconnue `404`, un mauvais type de
contenu `415`. Exemple de champs d'une erreur de validation :

```json
{
  "title": "Requête invalide",
  "status": 400,
  "detail": "Envoyez un objet JSON avec un message texte non vide de 1 à 1000 caractères."
}
```

Le champ `type` peut être omis par Spring : sa valeur implicite est alors
`about:blank`, conformément à la [section 3.1.1 de RFC 9457](https://www.rfc-editor.org/rfc/rfc9457.html#section-3.1.1).

`GET /actuator/health` renvoie `{"status":"UP"}` si le service fonctionne.
C'est le seul endpoint Actuator exposé ; les détails internes sont masqués.

## Règles et limites connues

La normalisation unifie la casse, retire les accents, les diacritiques arabes,
le tatweel et les caractères de formatage, puis regroupe les espaces. Les
lexiques sont chargés en UTF-8 et normalisés de la même façon que les messages.
Tous les lexiques sont consultés, ce qui permet un mélange de langues.

Chaque règle compte **une seule fois**, même si plusieurs mots correspondent.
Les raisons sont des textes fixes en français, jamais des extraits du message.

| Règle | Poids |
| --- | ---: |
| Lien présent | 20 |
| Lien raccourci ou domaine imitant une marque connue | 25 |
| Demande de code, mot de passe ou numéro de carte | 40 |
| Demande de paiement | 25 |
| Urgence | 15 |
| Menace de blocage, d'amende ou de poursuites | 15 |
| Prix, argent facile ou emploi irréaliste | 25 |

Le score est la somme plafonnée à 100. `FAIBLE` couvre 0–29, `SUSPECT` 30–59,
`ELEVE` 60–100. Il s'agit d'un score heuristique, **pas d'une probabilité de fraude**.

- Une demande de secret exige une expression explicite, telle que « envoyez votre
  code ». « Votre code est 123456, ne le partagez pas » ne déclenche pas cette
  règle. Une négation reconnue dans la même proposition inhibe la règle ; cette
  simplification peut aussi masquer une demande malveillante complexe. Les
  propositions sont séparées par `. ! ? ; ، ؛ ؟` ; les sauts de ligne sont déjà
  transformés en espaces par la normalisation.
- Une menace exige une formulation telle que « compte sera bloqué » ou « sous
  peine d'amende ». Une simple mention d'amende / `lghrama` n'est pas une menace.
  L'exemple imposé donne ainsi **20 + 25 + 15 = 60**, avec exactement trois raisons.
- Les mots contenus dans les liens ne déclenchent pas les règles textuelles.
  Les liens HTTP(S), `www.` et certains domaines sans protocole sont repérés
  par une expression régulière, qui n'est pas un analyseur exhaustif d'URL.
- Les domaines de marque et les raccourcisseurs sont une petite liste locale.
  Les domaines et sous-domaines officiels répertoriés ne déclenchent pas la règle
  d'imitation, mais un lien officiel n'est pas une garantie de sécurité.
  Quelques substitutions (`0/o`, `1/l`, `3/e`) et tirets sont reconnus ; les
  homographes Unicode, toutes les fautes et toutes les marques ne le sont pas.
- L'orthographe de la darija est très variable. Les variantes absentes des
  lexiques, les conjugaisons, les formulations indirectes, les citations et
  l'ironie peuvent échapper aux règles ou produire des faux positifs.
- Un vrai rappel de facture, une livraison ou un avertissement bancaire peuvent
  comporter un lien, un paiement ou une urgence. Ces signaux ne prouvent rien à
  eux seuls. Un score faible ne garantit pas non plus l'absence d'arnaque.
- Aucune métrique de détection réelle n'est revendiquée. Les exemples et les
  tests sont fictifs ; leur réussite vérifie le code, pas son efficacité sur
  des messages réels. Les données d'entraînement seront ajoutées au jalon 4.

## Confidentialité

Le corps du message reste uniquement en mémoire pendant la requête. Il n'existe
à ce stade ni stockage, ni cache de résultats, ni journalisation applicative du
message. Même `DemandeAnalyse.toString()` masque son contenu. Les erreurs
n'utilisent ni la valeur refusée ni le texte de l'exception.

Un lien trouvé dans un message n'est jamais ouvert, téléchargé ou résolu : seules
une expression régulière et `URI.getHost()` examinent sa syntaxe localement.

Les tests utilisent un marqueur fictif pour vérifier son absence des réponses et
de la sortie des journaux, y compris pour des entrées trop longues ou mal formées.
La vérification en base sera ajoutée **avec la base au jalon 3** ; elle n'est pas
simulée dans ce jalon.

## Fichiers importants

```text
api/
  pom.xml                         Dépendances et version Java
  mvnw / mvnw.cmd                  Maven Wrapper
  src/main/java/ma/emsi/fraudexa/
    FraudexaApplication.java       Démarrage
    analyse/                      Contrat HTTP, service, score et niveaux
    config/ConfigurationJson.java  Refus des conversions implicites en texte
    erreurs/GestionErreurs.java    Erreurs françaises sans données sensibles
    regles/                       Interface, sept règles, normalisation, lexiques
  src/main/resources/
    application.properties        Configuration et confidentialité
    regles/fr.properties          Expressions françaises
    regles/ar.properties          Expressions arabes
    regles/darija.properties       Darija en deux écritures
    regles/domaines.properties     Raccourcisseurs et marques
  src/test/java/ma/emsi/fraudexa/  Tests JUnit et API
.env.example                      Variables d'environnement documentées
```

## Vérifier

Exécuter `verify` avec les commandes ci-dessus. Maven compile, lance tous les
tests et construit le JAR exécutable. Les rapports réels sont produits dans
`api/target/surefire-reports/` (ce dossier n'est pas versionné).

La suite vérifie chaque règle dans les trois langues et les deux écritures de
la darija, la normalisation, les limites 29/30 et 59/60, le plafonnement à 100,
les messages légitimes difficiles, l'exemple imposé, les entrées invalides, les
erreurs françaises, la confidentialité des journaux et l'exposition d'Actuator.

Résultats réellement obtenus le 25 décembre 2026 sous Windows, avec Java 21.0.11
et `mvnw.cmd -B -ntp verify` : **107 tests, 0 échec, 0 erreur, 0 ignoré ; BUILD SUCCESS**.
Le JAR a aussi été lancé sur un port local temporaire : santé `UP`, exemple
imposé `200 / 60 / ELEVE / DEGRADE` avec trois raisons, message vide et trop long
`400`, `/actuator/env` `404`. Le texte fictif soumis était absent des réponses
et des journaux. Le processus de vérification a ensuite été arrêté.

Ces résultats vérifient le comportement programmé sur les cas de test ; ils ne
mesurent pas la précision de détection sur des arnaques réelles.
