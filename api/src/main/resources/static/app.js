"use strict";

// Exemples entièrement fictifs. Aucun lien n'est ouvert par l'application.
const EXEMPLES = {
  darija: "3afak khless lghrama dyalk lyoum f had lien : http://amende-maroc.example",
  francais: "Votre code est 123456, ne le partagez pas",
  arabe: "أرسل الرمز الآن لتأكيد حسابك"
};
const LIBELLES_NIVEAUX = { FAIBLE: "FAIBLE", SUSPECT: "SUSPECT", ELEVE: "ÉLEVÉ" };
const LIMITE_MESSAGE = 1000;
const DELAI_ANALYSE = 15000;

const formulaire = document.querySelector("#analysis-form");
const message = document.querySelector("#message");
const compteur = document.querySelector("#character-count");
const erreur = document.querySelector("#form-error");
const bouton = document.querySelector("#analyse-button");
const libelleBouton = document.querySelector("#button-label");
const attente = document.querySelector(".button-spinner");
const statut = document.querySelector("#analysis-status");
const exemples = document.querySelectorAll("[data-example]");
const carteResultat = document.querySelector("#result-card");
const resultat = document.querySelector("#analysis-result");
const resultatVide = document.querySelector("#empty-result");
const statutResultat = document.querySelector("#result-status");
const choixAvis = document.querySelector("#feedback-choices");
const boutonsAvis = document.querySelectorAll("[data-feedback]");
const infoAvis = document.querySelector("#feedback-info");
const lienResultat = document.querySelector("#result-link");
const INVITATION_AVIS = "Votre réponse aide à mesurer la qualité des analyses.";
let analyseEnCours = false;
let idAffiche = null;

// Un seul point d'accès au réseau : délai limité, aucune mise en cache, aucune journalisation.
async function appeler(url, options = {}) {
  const controleur = new AbortController();
  const minuterie = setTimeout(() => controleur.abort(), DELAI_ANALYSE);
  try {
    const reponse = await fetch(url, {
      ...options,
      headers: { "Content-Type": "application/json", "Accept": "application/json" },
      signal: controleur.signal,
      cache: "no-store",
      redirect: "error"
    });
    // Le corps d'une erreur n'est jamais lu : il pourrait contenir le message.
    const donnees = reponse.ok && reponse.status !== 204 ? await reponse.json() : null;
    return { ok: reponse.ok, statut: reponse.status, donnees };
  } catch {
    return { ok: false, statut: 0, tropLong: controleur.signal.aborted };
  } finally {
    clearTimeout(minuterie);
  }
}

function expliquerEchec(reponse, refus) {
  if (reponse.tropLong) return "L’analyse prend trop de temps. Réessayez dans quelques instants.";
  if (reponse.statut === 0) {
    return "Impossible de terminer l’analyse. Vérifiez que le service est accessible, puis réessayez.";
  }
  return refus[reponse.statut] ?? "L’analyse est indisponible pour le moment. Réessayez dans quelques instants.";
}

function problemeSaisie(texte) {
  // Même unité UTF-16 et même définition des blancs que dans l'API Java.
  if (!/[^\s\p{Z}\p{Cf}]/u.test(texte)) {
    return "Ajoutez un message à analyser. Les espaces seuls ne suffisent pas.";
  }
  if (texte.length > LIMITE_MESSAGE) {
    return "Le message dépasse 1 000 caractères. Raccourcissez-le avant de l’analyser.";
  }
  return null;
}

function effacerErreur() {
  erreur.hidden = true;
  erreur.textContent = "";
  message.removeAttribute("aria-invalid");
}

function afficherErreur(texte, saisieInvalide = false) {
  erreur.textContent = texte;
  erreur.hidden = false;
  if (saisieInvalide) {
    message.setAttribute("aria-invalid", "true");
    message.focus();
  } else {
    erreur.focus();
  }
}

function reinitialiserResultat() {
  resultat.hidden = true;
  resultatVide.hidden = false;
  statutResultat.textContent = "En attente";
  carteResultat.removeAttribute("data-level");
  idAffiche = null;
  statut.textContent = "";
}

function actualiserSaisie() {
  compteur.textContent = `${message.value.length.toLocaleString("fr-FR")} / 1 000`;
  compteur.classList.toggle("over-limit", message.value.length > LIMITE_MESSAGE);
  effacerErreur();
  reinitialiserResultat();
  if (message.value.length > LIMITE_MESSAGE) {
    erreur.textContent = problemeSaisie(message.value);
    erreur.hidden = false;
    message.setAttribute("aria-invalid", "true");
  }
}

function changerChargement(enCours) {
  analyseEnCours = enCours;
  bouton.disabled = enCours;
  message.readOnly = enCours;
  exemples.forEach(exemple => { exemple.disabled = enCours; });
  formulaire.setAttribute("aria-busy", String(enCours));
  carteResultat.setAttribute("aria-busy", String(enCours));
  attente.hidden = !enCours;
  libelleBouton.textContent = enCours ? "Analyse en cours…" : "Analyser";
  if (enCours) {
    statutResultat.textContent = "En cours";
    statut.textContent = "Analyse du message en cours.";
  }
}

function resultatValide(donnees) {
  if (!donnees || !Number.isInteger(donnees.score) || donnees.score < 0 || donnees.score > 100) {
    return false;
  }
  const niveauAttendu = donnees.score < 30 ? "FAIBLE" : donnees.score < 60 ? "SUSPECT" : "ELEVE";
  return donnees.niveau === niveauAttendu
    && typeof donnees.id === "string" && donnees.id.length > 0
    && Array.isArray(donnees.signaux) && donnees.signaux.every(signal => typeof signal === "string")
    && typeof donnees.conseil === "string" && donnees.conseil.length > 0
    && ["DEGRADE", "COMPLET"].includes(donnees.mode)
    && (donnees.mode === "DEGRADE" ? donnees.versionModele === null : typeof donnees.versionModele === "string");
}

function afficherResultat(donnees) {
  // Le niveau est validé avant son utilisation dans les attributs et les styles.
  carteResultat.dataset.level = donnees.niveau;
  document.querySelector("#score-value").textContent = String(donnees.score);
  document.querySelector("#risk-level").textContent = LIBELLES_NIVEAUX[donnees.niveau];
  document.querySelector("#risk-fill").style.height = `${donnees.score}%`;
  const jauge = document.querySelector("#risk-meter");
  jauge.setAttribute("aria-valuenow", String(donnees.score));
  jauge.setAttribute("aria-valuetext", `${donnees.score} sur 100, niveau ${LIBELLES_NIVEAUX[donnees.niveau]}`);

  const liste = document.querySelector("#signals-list");
  liste.replaceChildren();
  for (const signal of donnees.signaux) {
    const element = document.createElement("li");
    element.textContent = signal;
    element.dir = "auto";
    liste.append(element);
  }
  document.querySelector("#no-signals").hidden = donnees.signaux.length > 0;
  document.querySelector("#advice").textContent = donnees.conseil;
  idAffiche = donnees.id;
  lienResultat.href = `#analyse=${donnees.id}`;
  afficherAvis(donnees.avisCorrect ?? null);
  document.querySelector("#degraded-notice").hidden = donnees.mode !== "DEGRADE";
  resultatVide.hidden = true;
  resultat.hidden = false;
  statutResultat.textContent = "Terminée";
  statut.textContent = `Analyse terminée : score ${donnees.score} sur 100, niveau ${LIBELLES_NIVEAUX[donnees.niveau]}.`;
  document.querySelector("#result-title").focus();
}

function afficherAvis(correct) {
  boutonsAvis.forEach(boutonAvis => {
    boutonAvis.setAttribute("aria-pressed", String(boutonAvis.dataset.feedback === String(correct)));
  });
  infoAvis.textContent = correct === null ? INVITATION_AVIS : "Avis enregistré. Vous pouvez encore le changer.";
}

async function envoyerAvis(correct) {
  const id = idAffiche;
  choixAvis.disabled = true;
  const reponse = await appeler(`/api/analyses/${id}/avis`, { method: "PUT", body: JSON.stringify({ correct }) });
  choixAvis.disabled = false;
  if (id === idAffiche) {
    if (reponse.ok) afficherAvis(correct);
    else infoAvis.textContent = "Votre avis n’a pas été enregistré. Réessayez.";
    // La désactivation du groupe a retiré le focus du bouton utilisé.
    document.querySelector(`[data-feedback="${correct}"]`).focus();
  }
  if (reponse.ok) void actualiserStatistiques();
}

async function actualiserStatistiques() {
  const { ok, donnees } = await appeler("/api/statistiques");
  const section = document.querySelector("#statistics");
  const champs = ["total", "faibles", "suspects", "eleves", "avisCorrects", "avisIncorrects"];
  // Information secondaire : en cas d'échec, la section est masquée sans gêner l'analyse.
  section.hidden = !ok || !champs.every(champ => Number.isInteger(donnees?.[champ]) && donnees[champ] >= 0);
  if (section.hidden) return;
  document.querySelector("#statistics-empty").hidden = donnees.total > 0;
  document.querySelector("#statistics-content").hidden = donnees.total === 0;
  document.querySelectorAll("[data-count]").forEach(element => {
    element.textContent = donnees[element.dataset.count].toLocaleString("fr-FR");
  });
  document.querySelectorAll("[data-share]").forEach(element => {
    element.style.flexGrow = donnees[element.dataset.share];
    element.hidden = donnees[element.dataset.share] === 0;
  });
  const avis = donnees.avisCorrects + donnees.avisIncorrects;
  document.querySelector("#statistics-feedback").textContent = avis === 0
    ? "Aucun avis reçu pour le moment."
    : `Résultats jugés corrects : ${donnees.avisCorrects.toLocaleString("fr-FR")} sur ${avis.toLocaleString("fr-FR")} avis.`;
}

// Un résultat ouvert par son lien ne correspond plus au texte dès que celui-ci change.
function oublierLien() {
  if (location.hash.startsWith("#analyse=")) history.replaceState(null, "", location.pathname);
}

async function charger(url, options, refus) {
  changerChargement(true);
  const reponse = await appeler(url, options);
  changerChargement(false);
  if (reponse.ok && resultatValide(reponse.donnees)) {
    afficherResultat(reponse.donnees);
    return;
  }
  statutResultat.textContent = "À réessayer";
  statut.textContent = "L’analyse n’a pas abouti.";
  afficherErreur(reponse.ok
    ? "Le service a renvoyé une réponse inattendue. Réessayez dans quelques instants."
    : expliquerEchec(reponse, refus));
}

async function ouvrirDepuisLien() {
  const id = location.hash.match(/^#analyse=([0-9a-f-]{36})$/i)?.[1];
  if (!id || analyseEnCours) return;
  effacerErreur();
  reinitialiserResultat();
  await charger(`/api/analyses/${id}`, {}, { 404: "Ce résultat est introuvable. Vérifiez le lien." });
}

message.addEventListener("input", () => {
  oublierLien();
  actualiserSaisie();
});
exemples.forEach(exemple => {
  exemple.addEventListener("click", () => {
    message.value = EXEMPLES[exemple.dataset.example];
    oublierLien();
    actualiserSaisie();
    message.focus();
  });
});
boutonsAvis.forEach(boutonAvis => {
  boutonAvis.addEventListener("click", () => envoyerAvis(boutonAvis.dataset.feedback === "true"));
});
window.addEventListener("hashchange", ouvrirDepuisLien);

formulaire.addEventListener("submit", async evenement => {
  evenement.preventDefault();
  if (analyseEnCours) return;
  oublierLien();
  effacerErreur();
  reinitialiserResultat();
  const erreurSaisie = problemeSaisie(message.value);
  if (erreurSaisie) {
    afficherErreur(erreurSaisie, true);
    return;
  }
  await charger("/api/analyses", { method: "POST", body: JSON.stringify({ message: message.value }) },
    { 400: "Le message a été refusé. Vérifiez qu’il contient entre 1 et 1 000 caractères." });
  void actualiserStatistiques();
});

actualiserSaisie();
bouton.disabled = false;
// « void » : on n'attend pas la fin. appeler() traite déjà les erreurs du réseau.
void actualiserStatistiques();
void ouvrirDepuisLien();
