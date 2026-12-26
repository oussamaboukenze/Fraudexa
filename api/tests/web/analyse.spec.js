const { test, expect } = require("@playwright/test");

const EXEMPLE_DARIJA = "3afak khless lghrama dyalk lyoum f had lien : http://amende-maroc.example";
const REPONSE_FICTIVE = {
  id: "a0f074a9-4144-40de-9398-547e46ef1621",
  score: 30,
  niveau: "SUSPECT",
  signaux: ["Signal fictif pour le test d’interface."],
  conseil: "Conseil fictif de test.",
  mode: "DEGRADE",
  versionModele: null
};

test.beforeEach(async ({ page }) => {
  await page.goto("/");
});

test("accueil, ressources locales et rappel permanent", async ({ page }, testInfo) => {
  const erreurs = [];
  const erreursConsole = [];
  const origines = [];
  page.on("pageerror", erreur => erreurs.push(erreur.message));
  page.on("console", message => {
    if (message.type() === "error") erreursConsole.push(message.text());
  });
  page.on("request", requete => origines.push(new URL(requete.url()).origin));
  await page.reload();
  await expect(page).toHaveTitle("Fraudexa — Vérifiez avant d’agir");
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Vérifiez avant d’agir.");
  await expect(page.locator("#empty-result")).toBeVisible();
  await expect(page.locator("#analysis-result")).toBeHidden();
  await expect(page.locator("#character-count")).toHaveText("0 / 1 000");
  await expect(page.locator(".permanent-notice")).toContainText("Fraudexa donne un avis, pas une garantie.");
  expect(erreurs).toEqual([]);
  expect(erreursConsole).toEqual([]);
  expect(origines.every(origine => origine === new URL(page.url()).origin)).toBeTruthy();
  // Le bandeau ne doit pas recouvrir le titre du formulaire.
  await page.locator("#editor-title").click({ trial: true });
  await page.screenshot({ path: testInfo.outputPath("accueil.png"), fullPage: true });
});

test("exemple darija : vraie API, 60, ELEVE et trois raisons", async ({ page }, testInfo) => {
  await page.getByRole("button", { name: /Paiement urgent/ }).click();
  await expect(page.getByLabel("Quel message avez-vous reçu ?")).toHaveValue(EXEMPLE_DARIJA);
  await expect(page.locator("#character-count")).toHaveText(`${EXEMPLE_DARIJA.length} / 1 000`);
  await expect(page.locator("#analysis-result")).toBeHidden();
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#score-value")).toHaveText("60");
  await expect(page.locator("#risk-level")).toHaveText("ÉLEVÉ");
  await expect(page.getByRole("meter")).toHaveAttribute("aria-valuenow", "60");
  // La jauge se remplit réellement malgré la politique de sécurité (style autorisé via CSSOM).
  await expect.poll(async () => page.locator("#risk-fill").evaluate(
    element => element.getBoundingClientRect().height / element.parentElement.clientHeight
  )).toBeGreaterThan(0.5);
  await expect(page.locator("#signals-list li")).toHaveText([
    "Présence d'un lien.", "Demande de paiement.", "Incitation à agir dans l'urgence."
  ]);
  await expect(page.locator("#degraded-notice")).toBeVisible();
  await expect(page.locator("#advice")).toContainText("ne payez pas");
  await expect(page.locator("#result-title")).toBeFocused();
  await expect(page.getByRole("button", { name: "Oui", exact: true })).toHaveAttribute("aria-pressed", "false");
  await expect(page.getByRole("button", { name: "Non", exact: true })).toHaveAttribute("aria-pressed", "false");
  await page.screenshot({ path: testInfo.outputPath("resultat.png"), fullPage: true, animations: "disabled" });
});

test("un code reçu donne un score faible sans signal", async ({ page }) => {
  await page.getByRole("button", { name: /Code reçu/ }).click();
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#score-value")).toHaveText("0");
  await expect(page.locator("#risk-level")).toHaveText("FAIBLE");
  await expect(page.locator("#signals-list li")).toHaveCount(0);
  await expect(page.locator("#no-signals")).toBeVisible();
});

test("l'arabe utilise le sens de lecture automatique et la vraie API", async ({ page }) => {
  await page.getByRole("button", { name: /Demande de code/ }).click();
  const champ = page.getByLabel("Quel message avez-vous reçu ?");
  await expect(champ).toHaveAttribute("dir", "auto");
  await expect(champ).toHaveCSS("direction", "rtl");
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#score-value")).toHaveText("55");
  await expect(page.locator("#risk-level")).toHaveText("SUSPECT");
});

test("les messages blancs ne quittent pas le navigateur", async ({ page }) => {
  const requetes = [];
  page.on("request", requete => {
    if (requete.url().endsWith("/api/analyses")) requetes.push(requete);
  });
  for (const valeur of ["", "\n\t ", "\u00a0\u200f\u200b"]) {
    await page.locator("#message").fill(valeur);
    await page.getByRole("button", { name: "Analyser", exact: true }).click();
    await expect(page.locator("#form-error")).toContainText("Ajoutez un message");
    await expect(page.locator("#message")).toHaveAttribute("aria-invalid", "true");
    await expect(page.locator("#message")).toBeFocused();
  }
  expect(requetes).toHaveLength(0);
});

test("1001 caractères sont conservés dans le champ et refusés, 1000 sont acceptés", async ({ page }) => {
  let requetes = 0;
  page.on("request", requete => {
    if (requete.url().endsWith("/api/analyses")) requetes++;
  });
  await page.locator("#message").fill("a".repeat(1001));
  await expect(page.locator("#message")).toHaveValue("a".repeat(1001));
  await expect(page.locator("#character-count")).toHaveText(/1\s001 \/ 1 000/);
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#form-error")).toContainText("dépasse 1 000 caractères");
  expect(requetes).toBe(0);
  await page.locator("#message").fill("a".repeat(1000));
  await expect(page.locator("#form-error")).toBeHidden();
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#score-value")).toHaveText("0");
  expect(requetes).toBe(1);
});

test("le parcours fonctionne au clavier et place le focus sur le résultat", async ({ page }) => {
  await page.keyboard.press("Tab");
  await expect(page.getByRole("link", { name: "Aller au message à analyser" })).toBeFocused();
  await page.keyboard.press("Enter");
  await expect(page.locator("#message")).toBeFocused();
  await page.keyboard.type("Bonjour");
  await page.keyboard.press("Tab");
  await expect(page.getByRole("button", { name: "Analyser", exact: true })).toBeFocused();
  await page.keyboard.press("Enter");
  await expect(page.locator("#score-value")).toHaveText("0");
  await expect(page.locator("#result-title")).toBeFocused();
});

test("modifier le message masque immédiatement l'ancien résultat", async ({ page }) => {
  await page.getByRole("button", { name: /Paiement urgent/ }).click();
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#analysis-result")).toBeVisible();
  await page.locator("#message").fill("Un autre message");
  await expect(page.locator("#analysis-result")).toBeHidden();
  await expect(page.locator("#empty-result")).toBeVisible();
  await expect(page.locator("#result-status")).toHaveText("En attente");
});

test("pendant l'attente, la saisie et les doubles envois sont bloqués", async ({ page }) => {
  let liberer;
  const attente = new Promise(resolve => { liberer = resolve; });
  await page.route("**/api/analyses", async route => {
    await attente;
    await route.continue();
  });
  await page.locator("#message").fill("Bonjour");
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  try {
    await expect(page.getByRole("button", { name: "Analyse en cours…" })).toBeDisabled();
    await expect(page.locator("#message")).toHaveJSProperty("readOnly", true);
    await expect(page.locator("#analysis-form")).toHaveAttribute("aria-busy", "true");
    await expect(page.getByRole("button", { name: /Paiement urgent/ })).toBeDisabled();
    await expect(page.locator("#result-status")).toHaveText("En cours");
  } finally {
    liberer();
  }
  await expect(page.locator("#score-value")).toHaveText("0");
  await expect(page.locator("#message")).toHaveJSProperty("readOnly", false);
  await expect(page.getByRole("button", { name: "Analyser", exact: true })).toBeEnabled();
});

test("une erreur serveur est générique, sans fuite du corps, et permet un nouvel essai", async ({ page }) => {
  const canari = "CONFIDENTIEL_WEB_67e819";
  await page.route("**/api/analyses", route => route.fulfill({
    status: 500, contentType: "application/problem+json", body: JSON.stringify({ detail: canari })
  }));
  await page.locator("#message").fill("Bonjour");
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#form-error")).toContainText("indisponible pour le moment");
  await expect(page.locator("body")).not.toContainText(canari);
  await expect(page.locator("#form-error")).toBeFocused();
  await expect(page.locator("#message")).toHaveValue("Bonjour");
  await page.unroute("**/api/analyses");
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#score-value")).toHaveText("0");
  await expect(page.locator("#form-error")).toBeHidden();
});

test("une panne réseau affiche une erreur sans laisser l'interface bloquée", async ({ page }) => {
  await page.route("**/api/analyses", route => route.abort("failed"));
  await page.locator("#message").fill("Bonjour");
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#form-error")).toContainText("Impossible de terminer l’analyse");
  await expect(page.getByRole("button", { name: "Analyser", exact: true })).toBeEnabled();
});

test("un refus 400 du serveur est expliqué sans reproduire son corps", async ({ page }) => {
  await page.route("**/api/analyses", route => route.fulfill({
    status: 400, json: { detail: "CONTENU_PRIVE_A_NE_PAS_REPRODUIRE" }
  }));
  await page.locator("#message").fill("Bonjour");
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#form-error")).toContainText("Le message a été refusé");
  await expect(page.locator("body")).not.toContainText("CONTENU_PRIVE_A_NE_PAS_REPRODUIRE");
});

test("une requête trop lente est interrompue après quinze secondes", async ({ page }) => {
  await page.clock.install();
  await page.route("**/api/analyses", () => {});
  await page.locator("#message").fill("Bonjour");
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await page.clock.fastForward(16000);
  await expect(page.locator("#form-error")).toContainText("prend trop de temps");
  await expect(page.getByRole("button", { name: "Analyser", exact: true })).toBeEnabled();
});

test("une réponse incohérente n'est pas présentée comme un résultat", async ({ page }) => {
  await page.route("**/api/analyses", route => route.fulfill({
    json: { ...REPONSE_FICTIVE, score: 101 }
  }));
  await page.locator("#message").fill("Bonjour");
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#form-error")).toContainText("réponse inattendue");
  await expect(page.locator("#analysis-result")).toBeHidden();
});

test("les raisons et conseils contenant du HTML restent du texte", async ({ page }) => {
  const balise = '<img src="https://fraudexa.invalid/fictif" onerror="window.injection=true">';
  const requetesExternes = [];
  page.on("request", requete => {
    if (requete.url().includes("fraudexa.invalid")) requetesExternes.push(requete);
  });
  await page.route("https://fraudexa.invalid/**", route => route.abort());
  await page.route("**/api/analyses", route => route.fulfill({
    json: { ...REPONSE_FICTIVE, signaux: [balise], conseil: balise }
  }));
  await page.locator("#message").fill("Bonjour");
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#signals-list li")).toHaveText([balise]);
  await expect(page.locator("#advice")).toHaveText(balise);
  await expect(page.locator("#analysis-result img")).toHaveCount(0);
  expect(requetesExternes).toHaveLength(0);
  expect(await page.evaluate(() => window.injection)).toBeUndefined();
});

test("l'avis de mode dégradé est masqué pour une réponse COMPLET simulée", async ({ page }) => {
  await page.route("**/api/analyses", route => route.fulfill({
    json: { ...REPONSE_FICTIVE, mode: "COMPLET", versionModele: "fixture-interface" }
  }));
  await page.locator("#message").fill("Bonjour");
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#score-value")).toHaveText("30");
  await expect(page.locator("#risk-level")).toHaveText("SUSPECT");
  await expect(page.locator("#degraded-notice")).toBeHidden();
});

test("aucun défilement horizontal à 320 pixels, même avec un long texte arabe", async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 800 });
  await page.locator("#message").fill("رسالة".repeat(150));
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(320);
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#analysis-result")).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(320);
});

test("le niveau SUSPECT, le plus long, reste dans la carte à toutes les largeurs", async ({ page }) => {
  await page.getByRole("button", { name: /Demande de code/ }).click();
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#risk-level")).toHaveText("SUSPECT");
  for (const width of [320, 390, 620, 861, 900, 1041, 1440]) {
    await page.setViewportSize({ width, height: 900 });
    const depassement = await page.locator("#risk-level").evaluate(element => element.scrollWidth - element.clientWidth);
    expect(depassement, `largeur ${width}`).toBeLessThanOrEqual(0);
  }
});

test("les textes restent lisibles : 12 pixels minimum, 14 pour les consignes de prudence", async ({ page }) => {
  await page.getByRole("button", { name: /Paiement urgent/ }).click();
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#analysis-result")).toBeVisible();
  const tropPetits = await page.evaluate(() => [...document.querySelectorAll("body *")]
    .filter(element => element.checkVisibility() && element.innerText?.trim())
    .filter(element => parseFloat(getComputedStyle(element).fontSize) < 12)
    .map(element => element.innerText));
  expect(tropPetits).toEqual([]);
  for (const consigne of [".permanent-notice p", "#advice"]) {
    const taille = await page.locator(consigne).evaluate(element => parseFloat(getComputedStyle(element).fontSize));
    expect(taille).toBeGreaterThanOrEqual(14);
  }
});

test("les exemples forment un groupe nommé pour les lecteurs d'écran", async ({ page }) => {
  const groupe = page.getByRole("group", { name: /exemple fictif/ });
  await expect(groupe.getByRole("button")).toHaveCount(3);
});

test("le message reste hors du stockage navigateur, de l'URL et de la console", async ({ page }) => {
  const canari = "PRIVE_NAVIGATEUR_7e1460";
  const consoleMessages = [];
  page.on("console", message => consoleMessages.push(message.text()));
  await page.locator("#message").fill(canari);
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#analysis-result")).toBeVisible();
  expect(await page.evaluate(() => ({ local: localStorage.length, session: sessionStorage.length })))
    .toEqual({ local: 0, session: 0 });
  expect(page.url()).not.toContain(canari);
  expect(consoleMessages.join("\n")).not.toContain(canari);
  await expect(page.locator("#analysis-result")).not.toContainText(canari);
});

async function analyserBonjour(page) {
  await page.locator("#message").fill("Bonjour");
  await page.getByRole("button", { name: "Analyser", exact: true }).click();
  await expect(page.locator("#analysis-result")).toBeVisible();
}

test("un avis est enregistré, modifiable et retrouvé avec le lien du résultat", async ({ page }) => {
  await analyserBonjour(page);
  const oui = page.getByRole("button", { name: "Oui", exact: true });
  const non = page.getByRole("button", { name: "Non", exact: true });
  await oui.click();
  await expect(page.locator("#feedback-info")).toContainText("Avis enregistré");
  await expect(oui).toHaveAttribute("aria-pressed", "true");
  await expect(oui).toBeFocused();
  await non.click();
  await expect(non).toHaveAttribute("aria-pressed", "true");
  await expect(oui).toHaveAttribute("aria-pressed", "false");

  await page.getByRole("link", { name: "Lien vers ce résultat" }).click();
  await expect(page).toHaveURL(/#analyse=[0-9a-f-]{36}$/);
  await page.reload();
  await expect(page.locator("#score-value")).toHaveText("0");
  await expect(page.locator("#message")).toHaveValue("");
  await expect(non).toHaveAttribute("aria-pressed", "true");

  await page.locator("#message").fill("Autre message");
  await expect(page.locator("#analysis-result")).toBeHidden();
  await expect(page).not.toHaveURL(/analyse=/);
});

test("un avis refusé par le serveur n'est pas présenté comme enregistré", async ({ page }) => {
  await analyserBonjour(page);
  await page.route("**/avis", route => route.fulfill({ status: 500, body: "" }));
  await page.getByRole("button", { name: "Oui", exact: true }).click();
  await expect(page.locator("#feedback-info")).toContainText("n’a pas été enregistré");
  await expect(page.getByRole("button", { name: "Oui", exact: true })).toHaveAttribute("aria-pressed", "false");
});

test("un lien inconnu est expliqué", async ({ page }) => {
  await page.goto("/#analyse=00000000-0000-4000-8000-000000000000");
  await page.reload();
  await expect(page.locator("#form-error")).toContainText("Ce résultat est introuvable");
  await expect(page.locator("#analysis-result")).toBeHidden();
});

test("les statistiques augmentent après une analyse et un avis", async ({ page }) => {
  await analyserBonjour(page);
  const total = page.locator("[data-count=total]");
  await expect(total).toHaveText(/\d/);
  await page.reload();
  await expect(total).toHaveText(/\d/);
  const avant = Number((await total.textContent()).replace(/\D/g, ""));
  await analyserBonjour(page);
  await expect(total).toHaveText(String(avant + 1));
  await page.getByRole("button", { name: "Oui", exact: true }).click();
  await expect(page.locator("#statistics-feedback")).toContainText(/Résultats jugés corrects : \d+ sur \d+ avis/);
});

test("statistiques vides ou indisponibles : l'analyse reste utilisable", async ({ page }) => {
  await page.route("**/api/statistiques", route => route.fulfill({
    json: { total: 0, faibles: 0, suspects: 0, eleves: 0, avisCorrects: 0, avisIncorrects: 0 }
  }));
  await page.reload();
  await expect(page.locator("#statistics-empty")).toBeVisible();
  await expect(page.locator("#statistics-content")).toBeHidden();
  await page.unroute("**/api/statistiques");
  await page.route("**/api/statistiques", route => route.fulfill({ status: 500, body: "" }));
  await analyserBonjour(page);
  await expect(page.locator("#statistics")).toBeHidden();
  await expect(page.locator("#form-error")).toBeHidden();
});

test("sans JavaScript, aucun envoi accidentel du message dans l'URL", async ({ browser, page }) => {
  const contexte = await browser.newContext({ javaScriptEnabled: false });
  try {
    const sansScript = await contexte.newPage();
    await sansScript.goto(page.url());
    // Cibler le paragraphe : Playwright ignore le texte porté par la balise noscript.
    const avis = sansScript.locator(".noscript-notice");
    await expect(avis).toContainText("Activez JavaScript");
    await expect(avis).toBeInViewport();
    await expect(sansScript.getByRole("button", { name: "Analyser", exact: true })).toBeDisabled();
    await expect(sansScript.locator("#analysis-form")).toHaveAttribute("method", "post");
  } finally {
    await contexte.close();
  }
});
