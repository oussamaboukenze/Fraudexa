# Fraudexa

Projet étudiant d'analyse de messages suspects en français, arabe et darija
(alphabet arabe et lettres/chiffres latins). L'objectif est de produire un score
explicable, des raisons et un conseil, avec du code simple à présenter à l'oral.

**Fraudexa donne un avis, pas une garantie. Ne communiquez jamais un code ou un mot de passe.**

## Sommaire

- [Prérequis et versions](#prérequis-et-versions)
- [Démarrer sous Windows (PowerShell)](#démarrer-sous-windows-powershell)
- [Démarrer sous Linux / macOS](#démarrer-sous-linux--macos)
- [Démarrer avec Docker](#démarrer-avec-docker)
- [Configuration](#configuration)
- [Base de données](#base-de-données)
- [Modèle Python et mode COMPLET](#modèle-python-et-mode-complet)
- [Page web](#page-web)
- [API](#api)
- [Règles et limites connues](#règles-et-limites-connues)
- [Confidentialité](#confidentialité)
- [Fichiers importants](#fichiers-importants)
- [Branches et commits](#branches-et-commits)
- [Vérifier](#vérifier)
- [Pipeline](#pipeline)
- [Licence](#licence)

## État

L'application contient Spring Boot, sept règles, une base de données, la page web
française à la racine `/` et `GET /actuator/health`. Un service Python ajoute l'avis d'un modèle
(mode `COMPLET`) ; s'il est indisponible, l'analyse continue avec les règles seules
(mode `DEGRADE`). Le **résultat** est enregistré : on peut le consulter,
donner un avis et voir des statistiques. Le **message** n'est jamais enregistré.
Les résultats de plus de 30 jours sont purgés automatiquement par défaut, et l'API
est protégée par un plafond de taille, une limitation de débit et des en-têtes de sécurité.

1. **Réalisé :** API et règles.
2. **Réalisé :** page web française, utilisable au clavier et adaptée au mobile.
3. **Réalisé :** PostgreSQL / H2 local, migrations, consultation, avis et statistiques.
4. **Réalisé :** service Python, données synthétiques et jeux publics, entraînement, évaluation et mode `COMPLET`.
5. **Réalisé :** images Docker et lancement complet avec Compose.
6. **Réalisé :** pipeline, Kubernetes, infrastructure en code, déploiement automatique et supervision.

Voir le [guide DevOps](docs/guide.md) (installation et schéma) et le [rapport](docs/rapport.md) (choix et résultats).
Le serveur cloud reste à créer : il faut un compte Azure.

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

Ouvrir ensuite **http://127.0.0.1:8080/** dans un navigateur. Les fichiers HTML,
CSS et JavaScript sont servis directement par Spring, sur le même port que l'API.
Aucun outil de compilation web ou service externe n'est nécessaire. Le service Python
du mode `COMPLET` est facultatif : voir [Modèle Python](#modèle-python-et-mode-complet).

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

## Démarrer avec Docker

Seul Docker est nécessaire. Créer à la racine un fichier `.env`, ignoré par Git, avec un mot
de passe de votre choix pour la base : `DB_PASSWORD=...`. Puis :

```powershell
docker compose up -d --build
docker compose ps
```

La page est sur <http://localhost:8080> ; `PORT_WEB=8081` dans `.env` change ce port. La première
construction télécharge les images, les dépendances et les jeux publics, puis entraîne le modèle.

| Service | Image | Rôle |
| --- | --- | --- |
| `api` | `api/Dockerfile` | Page web et API Java, seul service ouvert, sur `127.0.0.1` |
| `modele` | `modele/Dockerfile` | Prédictions Python ; sans lui, l'API passe en `DEGRADE` |
| `db` | `postgres:17-alpine` | Résultats, gardés dans le volume `donnees-db` |

- **Deux étapes par image** : la première compile ou entraîne, la seconde ne garde que le nécessaire.
- `api` et `modele` tournent avec l'utilisateur `10001`, sans privilège Linux, sur un disque en
  lecture seule. Aucun mot de passe n'est dans une image.
- `db` et `modele` sont sur un réseau interne sans accès à Internet.
- `docker compose down` arrête tout et garde les données ; ajouter `-v` les **supprime**.
- Changer `DB_PASSWORD` après le premier démarrage ne change pas le mot de passe déjà enregistré
  dans le volume de la base.
- Derrière Docker, tous les clients peuvent avoir la même adresse IP pour l'API : ils partagent
  alors la même limite d'analyses par minute.

## Configuration

Le serveur écoute par défaut sur `http://127.0.0.1:8080`. Les paramètres de
déploiement se lisent dans les variables d'environnement :

| Variable | Valeur locale par défaut | Rôle |
| --- | --- | --- |
| `SERVER_ADDRESS` | `127.0.0.1` | Adresse d'écoute locale |
| `SERVER_PORT` | `8080` | Port HTTP |
| `DB_URL` | fichier H2 `api/data/fraudexa` | Adresse JDBC de la base |
| `DB_USER` | `sa` | Utilisateur de la base |
| `DB_PASSWORD` | vide | Mot de passe de la base, à ne jamais versionner |
| `MODELE_URL` | `http://127.0.0.1:8000` | Adresse du service Python (vide : règles seules) |
| `MODELE_DELAI_MS` | `1500` | Attente maximale du modèle avant le repli |
| `MODELE_PORT` | `8000` | Port du service Python, à accorder avec `MODELE_URL` |
| `MODELE_HOTE` | `127.0.0.1` | Adresse d'écoute du service Python (`0.0.0.0` dans son image) |
| `LIMITE_CORPS_OCTETS` | `16384` | Taille maximale d'un corps JSON en octets (`413` au-delà) |
| `LIMITE_ANALYSES_PAR_MINUTE` | `30` | Analyses `POST` par minute et par adresse IP (`0` désactive) |
| `LIMITE_AVIS_PAR_MINUTE` | `60` | Avis `PUT` par minute et par adresse IP (`0` désactive) |
| `RETENTION_JOURS` | `30` | Âge de purge des résultats en jours (`0` désactive la purge) |
| `PURGE_CRON` | `0 0 3 * * *` | Planification quotidienne de la purge |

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
journaux d'accès Tomcat. Avec H2, aucun secret n'est nécessaire.

## Base de données

Sans configuration, les résultats vont dans un fichier **H2** créé dans `api/data/`
(ignoré par Git) quand on démarre depuis `api/`. Une seule instance peut ouvrir ce
fichier à la fois. Pour repartir de zéro, arrêter l'application puis supprimer `api/data/`.

Pour utiliser **PostgreSQL**, créer un utilisateur et une base, par exemple dans `psql` :

```sql
create user fraudexa password 'choisir-un-mot-de-passe';
create database fraudexa owner fraudexa;
```

puis définir les variables avant le démarrage :

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/fraudexa'
$env:DB_USER = 'fraudexa'
$env:DB_PASSWORD = 'le-mot-de-passe-choisi'
```

Flyway crée les tables au démarrage avec
`src/main/resources/db/migration/V1__creer_analyses.sql` et ajoute la colonne
`version` avec `V2__ajouter_version_analyse.sql`, identiques pour les deux bases.
Hibernate vérifie ensuite que les tables correspondent au code. Une migration
déjà appliquée ne se modifie pas : ajouter un fichier `V3__...sql`.

| Table | Contenu |
| --- | --- |
| `analyses` | Identifiant, date, score, niveau, mode, version du modèle, avis (vide, vrai ou faux), `version` (verrou optimiste) |
| `signaux` | Raisons fixes de chaque analyse, dans leur ordre d'affichage |

Par défaut, une purge planifiée chaque nuit supprime les analyses de plus de
30 jours et leurs signaux (`RETENTION_JOURS=30`, `0` désactive la purge). Deux
modifications simultanées du même avis ne s'écrasent pas silencieusement : la
seconde reçoit `409`.

Si la base est inaccessible au démarrage, l'application ne démarre pas. Si elle tombe
ensuite, l'analyse répond `500`. Les résultats ne sont pas supprimés automatiquement
en cas de panne.

## Modèle Python et mode `COMPLET`

Le service Python est facultatif. S'il répond, l'analyse est en mode `COMPLET` ; sinon
elle continue avec les règles, en mode `DEGRADE`.

### Démarrer le service

Python **3.12 ou supérieur** est nécessaire (testé avec 3.12.16 et 3.15.3). Dans un
deuxième terminal, depuis la racine du projet :

```powershell
Set-Location C:\Users\PC\Documents\Fraudexa\modele
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe telecharger.py
.\.venv\Scripts\python.exe entrainer.py
.\.venv\Scripts\python.exe service.py
```

```bash
cd Fraudexa/modele
python3 -m venv .venv
.venv/bin/python -m pip install -r requirements.txt
.venv/bin/python telecharger.py
.venv/bin/python entrainer.py
.venv/bin/python service.py
```

`telecharger.py` récupère deux jeux publics sur Zenodo (environ 8 Mo sur le disque). Tout sauf
`service.py` ne sert qu'une fois. L'entraînement dure moins d'une minute et doit être refait si les données, le code ou scikit-learn changent. Les deux
services peuvent démarrer dans n'importe quel ordre : l'API interroge le modèle à chaque
analyse et repasse seule en `COMPLET` dès qu'il répond.

### Fonctionnement

1. `normalisation.py` réduit les variantes d'écriture, comme `Normalisation.java`. Les
   liens deviennent un même mot et les nombres isolés deviennent `0`, pour que le modèle
   n'apprenne ni une adresse ni un montant.
2. **TF-IDF** transforme le message en morceaux de 3 à 5 caractères, plus lourds s'ils sont
   rares. `khless` et `khelles` partagent ainsi des morceaux.
3. Une **régression logistique** donne une probabilité entre 0 et 1.
4. Java calcule `score = moyenne(score des règles, 100 × probabilité)`, arrondie. À partir
   de 0,5, la raison « Formulation proche d'arnaques fictives apprises par le modèle. » est ajoutée.

L'exemple imposé obtient 60 avec les règles et 76 en mode `COMPLET`. Le modèle peut aussi
**faire baisser** un score : un message à 60 selon les règles descend à 30 si le modèle est
certain qu'il est légitime. Il reste alors `SUSPECT`, jamais `FAIBLE`. En revanche, un message
à 40, par exemple une demande de code seule, peut descendre à 20 et devenir `FAIBLE`.
Le score n'est toujours pas une probabilité de fraude.

### Repli

L'API revient aux règles si le service est arrêté, dépasse `MODELE_DELAI_MS`, renvoie une
erreur, une redirection ou une réponse invalide (probabilité hors de 0–1, version absente).
L'utilisateur reçoit toujours `200` avec `"mode":"DEGRADE"` et la page l'indique. Le journal
contient une ligne au début de la panne et une au retour, sans le message.
Pour voir le repli : arrêter `service.py` avec `Ctrl+C`, analyser, puis le relancer.

### Données

- `donnees/gabarits.txt` : 128 phrases à trous fictives, écrites pour ce projet, 16 arnaques et
  16 messages légitimes pour chacune des quatre écritures. `donnees.py` en tire 912 variantes.
- **VISH-DARIJA-TTS** : dialogues téléphoniques synthétiques en darija, arnaques et conversations
  ordinaires, dans les deux écritures.
- **Arabic SMS Spam** : vrais SMS arabes d'Égypte. Seuls les messages ordinaires servent à
  l'entraînement ; les « spam » sont surtout des publicités et ne servent qu'au test.
- `donnees/test_manuel.csv` : 80 autres messages fictifs, jamais utilisés pour l'entraînement ni
  pour choisir les réglages.

Auteurs, licences CC BY 4.0 et modifications : [`modele/donnees/SOURCES.md`](modele/donnees/SOURCES.md).
Environ 30 % des dialogues (par thème) et des SMS sont réservés au test. Sans les jeux publics,
l'entraînement fonctionne avec les gabarits seuls, mais donne un autre modèle que celui mesuré ici.

### Évaluation

La validation croisée garde toutes les variantes d'une phrase du même côté : sans cela, le
modèle serait testé sur des phrases presque apprises. Les réglages ont été choisis avec elle
seule. **Précision** : part de vraies arnaques parmi les alertes. **Rappel** : part des arnaques
trouvées. Pour l'application, une alerte est un niveau `SUSPECT` ou `ELEVE`.

Application entière, avec les règles seules, puis avec le modèle entraîné sur les gabarits seuls
(« avant ») et avec les jeux publics (« après »). Un message réservé sur cinq a été envoyé à l'API :

| Jeu de test | Mesure | Règles seules | Avant | Après |
| --- | --- | ---: | ---: | ---: |
| Jeu manuel, 40 arnaques | trouvées | 3 | 32 | 27 |
| Jeu manuel, 40 légitimes | fausses alertes | 0 | 7 | 5 |
| Dialogues darija, 302 messages | exactitude | 51,3 % | 84,4 % | 99,7 % |
| SMS arabes ordinaires réels, 91 | fausses alertes | 0 % | 5,5 % | 0 % |
| Publicités arabes réelles, 88 | alertes | 37,5 % | 62,5 % | 58,0 % |

| Application, jeu manuel (arnaques trouvées / fausses alertes, sur 10) | Avant | Après |
| --- | ---: | ---: |
| Français | 8 / 1 | 6 / 1 |
| Arabe | 6 / 1 | 5 / 1 |
| Darija, lettres arabes | 10 / 2 | 8 / 1 |
| Darija, lettres latines | 8 / 3 | 8 / 2 |

| Modèle seul | Messages | Exactitude | Précision | Rappel |
| --- | ---: | ---: | ---: | ---: |
| Gabarits, validation croisée | 912 | 83,8 % | 83,2 % | 89,0 % |
| Jeu manuel | 80 | 78,7 % | 82,9 % | 72,5 % |
| Dialogues darija réservés | 1 507 | 99,7 % | 99,8 % | 99,8 % |

À lire avec prudence :

- **Le résultat est partagé.** Les jeux publics réduisent les fausses alertes, mais l'application
  trouve 5 arnaques de moins sur le jeu manuel. Avec 80 messages, l'écart reste incertain.
- **99,7 % n'est pas l'efficacité réelle.** Les dialogues de test ont été fabriqués de la même façon
  que ceux appris. Le modèle en reconnaît en partie le style : il signale aussi 53 % des phrases de
  la *victime* dans les dialogues d'arnaque.
- Plus de la moitié des publicités arabes déclenchent une alerte.
- Aucun jeu ouvert n'a été trouvé pour le français : il ne repose que sur des messages fictifs.
- Le jeu manuel a le même auteur que les gabarits. Beaucoup de ses arnaques évitent les expressions
  des lexiques, ce qui **désavantage les règles seules**.
- Aucune vraie arnaque n'a été utilisée : ces chiffres ne mesurent pas l'efficacité réelle.

`python entrainer.py` réécrit `evaluation.json` (modèle seul). Pour l'application entière,
lancer l'API avec `LIMITE_ANALYSES_PAR_MINUTE=0` et une base de test, puis `python comparer.py`,
avec le service démarré ou arrêté.

### Contrat du service

| Requête | Réponse |
| --- | --- |
| `POST /predictions` avec `{"message":"..."}` | `200` : `{"probabilite":0.78,"version":"tfidf-logreg-be885295"}` |
| `GET /sante` | `200` : `{"status":"UP","version":"..."}` |

Une entrée invalide donne `400` sans recopier la valeur. Par défaut, le service n'écoute que sur
`127.0.0.1`, n'a pas d'authentification et n'est pas destiné à être exposé. Il ne journalise
ni les requêtes ni les messages. Le modèle enregistré (`artefacts/`, ignoré par Git) est un
fichier joblib : n'en charger aucun venu d'ailleurs, car il peut exécuter du code.

### Tests Python

```powershell
.\.venv\Scripts\python.exe -m pip install -r requirements-dev.txt
.\.venv\Scripts\python.exe -m pytest
```

## Page web

- Saisie avec sens de lecture automatique (`dir="auto"`) et compteur UTF-16
  identique à la validation Java. Un message dépassant 1 000 caractères est
  conservé dans le champ, signalé et bloqué avant l'envoi : aucun tronquage silencieux.
- Trois exemples clairement fictifs : paiement urgent en darija, code reçu en
  français et demande de code en arabe. Un exemple remplit le champ sans envoyer
  de requête ; l'utilisateur déclenche l'analyse.
- Présentation en conversation : le message reçu est une bulle, l'analyse est la
  réponse. La jauge est une bulle qui se remplit selon le score. Le bleu cobalt
  représente la protection ; menthe, ambre et rouge sont réservés aux trois niveaux.
- Score, niveau en texte et en couleur, raisons et conseil. Un avis clair indique
  le mode `DEGRADE`. Le rappel de prudence reste présent, quel que soit le résultat.
- Chargement avec contrôles temporairement bloqués, erreurs explicites, délai
  maximal de 15 secondes côté navigateur et possibilité de réessayer. Modifier
  le message masque l'ancien résultat pour ne pas le confondre avec une nouvelle analyse.
- Navigation au clavier, lien d'évitement, focus visible, annonces des états,
  focus placé sur le résultat ou l'erreur, mise en page à une colonne sur petit écran.
  Aucun texte sous 12 pixels, consignes de prudence à 14 pixels au moins, contrastes mesurés
  à 4,5:1 au minimum pour le texte et 3:1 pour le contour du champ. Sans JavaScript,
  un avis placé avant le formulaire explique pourquoi l'analyse est impossible.
- Aucune dépendance JavaScript à l'exécution, police distante, publicité,
  statistique d'usage ou ressource externe. Aucun message dans l'URL, le stockage
  navigateur, la console ou un lien cliquable. Les contenus dynamiques sont
  rendus avec `textContent` et des éléments DOM, jamais interprétés comme du HTML.

- « Résultat correct ? » enregistre l'avis Oui ou Non, que l'on peut changer. Un échec
  est annoncé et l'avis n'est alors pas affiché comme enregistré.
- « Lien vers ce résultat » ouvre `/#analyse=<identifiant>`. Il montre le résultat, pas
  le message. Toute personne ayant le lien peut le consulter et changer l'avis : il n'y
  a pas de compte utilisateur.
- « Les analyses enregistrées » affiche uniquement des totaux. Si les statistiques sont
  indisponibles, la section disparaît sans gêner l'analyse.
- Toutes les réponses portent une `Content-Security-Policy` stricte (`default-src 'self'`,
  `script-src 'self'`, `style-src 'self'`, `frame-ancestors 'none'`), `X-Content-Type-Options: nosniff`,
  `X-Frame-Options: DENY` et `Referrer-Policy: no-referrer`. Les réponses `/api/` ne sont pas
  mises en cache (`Cache-Control: no-store`).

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

Réponse attendue sans le service Python, avec un UUID différent à chaque appel :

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

`DEGRADE` signifie que seules les règles ont répondu. En mode `COMPLET`, `versionModele`
contient la version du modèle. Le code HTTP est `200` pour une analyse valide.

### Consulter, donner un avis, voir les statistiques

| Requête | Réponse |
| --- | --- |
| `GET /api/analyses/{id}` | `200` : mêmes champs, plus `dateCreation` et `avisCorrect` (`null`, `true` ou `false`) |
| `PUT /api/analyses/{id}/avis` avec `{"correct":true}` | `204` : avis enregistré ; un nouvel appel le remplace |
| `GET /api/statistiques` | `200` : `total`, `faibles`, `suspects`, `eleves`, `avisCorrects`, `avisIncorrects` |

Un identifiant inconnu ou mal formé donne `404`, un avis invalide `400`. Les
statistiques d'avis disent ce que pensent les utilisateurs ; ce n'est pas une mesure
scientifique de la précision.

### Erreurs et santé

Les erreurs sont des Problem Details RFC 9457 en français, avec le type de
contenu `application/problem+json`, sans message soumis ni trace technique.
Une entrée invalide donne `400`, une route inconnue `404`, un mauvais type de
contenu `415`. Un identifiant d'analyse qui n'est pas un UUID donne aussi `404`.
Un conflit de modification simultanée d'un avis donne `409` avec le titre
« Conflit de modification ». Exemple de champs d'une erreur de validation :

```json
{
  "title": "Requête invalide",
  "status": 400,
  "detail": "Envoyez un objet JSON avec un message texte non vide de 1 à 1000 caractères."
}
```

Le champ `type` peut être omis par Spring : sa valeur implicite est alors
`about:blank`, conformément à la [section 3.1.1 de RFC 9457](https://www.rfc-editor.org/rfc/rfc9457.html#section-3.1.1).

`GET /actuator/health` renvoie `"status":"UP"` si le service et sa base fonctionnent.
C'est le seul endpoint Actuator exposé ; les détails internes sont masqués.

### Protections des requêtes

- Un corps JSON dépassant `LIMITE_CORPS_OCTETS` (16 Kio par défaut) est refusé avant
  lecture complète par l'application avec `413` « Requête trop volumineuse », même si
  l'en-tête `Content-Length` est absent (lecture plafonnée dans le filtre).
- Les écritures sont limitées par fenêtre fixe d'une minute et par adresse IP :
  `30` analyses `POST` et `60` avis `PUT` par défaut. Au-delà : `429` « Trop de requêtes »
  avec `Retry-After: 60`. La limite se règle par variable d'environnement ; `0` la désactive.
- Les réponses `413` et `429` sont des Problem Details fixes ; elles ne recopient jamais
  le corps reçu ni le message. Le compteur de débit reste en mémoire, sans journaliser
  d'adresse IP. Si le service est placé derrière un proxy, `X-Forwarded-For` n'est pas
  utilisé : tous les clients seraient comptés sous l'adresse du proxy.

## Règles et limites connues

La normalisation unifie la casse, retire les accents, les diacritiques arabes,
le tatweel et les caractères de formatage, unifie les variantes de lettres arabes
(`أ إ آ ٱ` → `ا`, `ى` → `ي`, `ة` → `ه`, `ؤ` → `و`, `ئ` → `ي`), puis regroupe les
espaces. Les lexiques sont chargés en UTF-8 et normalisés de la même façon que les
messages. Tous les lexiques sont consultés, ce qui permet un mélange de langues.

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

Le score des règles est la somme plafonnée à 100 ; le mode `COMPLET` en fait la moyenne avec le modèle. `FAIBLE` couvre 0–29, `SUSPECT` 30–59,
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
  sans tenir compte de la casse par une expression régulière, qui n'est pas un
  analyseur exhaustif d'URL.
- Les domaines de marque et les raccourcisseurs sont une petite liste locale.
  Les domaines et sous-domaines officiels répertoriés ne déclenchent pas la règle
  d'imitation, mais un lien officiel n'est pas une garantie de sécurité.
  Quelques substitutions (`0/o`, `1/l`, `3/e`) et tirets sont reconnus. Une marque
  n'est cherchée que comme étiquette entière du domaine ou mot séparé par un tiret :
  `paypal-securite.example` et `pay-pal.example` sont signalés, `notpaypal.example`
  et `myameli.example` ne le sont plus. En contrepartie, une imitation collée comme
  `paypalsecurite.example`, les homographes Unicode et toutes les marques ne sont
  pas reconnus.
- L'orthographe de la darija est très variable. Les variantes absentes des
  lexiques, les conjugaisons, les formulations indirectes, les citations et
  l'ironie peuvent échapper aux règles ou produire des faux positifs.
- Un vrai rappel de facture, une livraison ou un avertissement bancaire peuvent
  comporter un lien, un paiement ou une urgence. Ces signaux ne prouvent rien à
  eux seuls. Un score faible ne garantit pas non plus l'absence d'arnaque.
- Aucune métrique de détection réelle n'est revendiquée. Les arnaques d'entraînement et de
  test sont fictives ou synthétiques ; elles ne mesurent pas l'efficacité sur de vraies arnaques.

## Confidentialité

Le corps du message reste uniquement en mémoire pendant la requête. Il est transmis au
service Python, par défaut sur la même machine, qui ne l'enregistre ni ne le journalise.
Si `MODELE_URL` désigne une autre machine, le message quitte la vôtre. La base n'a aucune
colonne pour le recevoir : seuls le score, le niveau et des raisons fixes sont
enregistrés. Le message n'est ni mis en cache ni journalisé. Pour une erreur interne,
seul le type de l'exception est journalisé, jamais son texte. Même `DemandeAnalyse.toString()` masque son contenu. Les erreurs
n'utilisent ni la valeur refusée ni le texte de l'exception.

Un lien trouvé dans un message n'est jamais ouvert, téléchargé ou résolu : seules
une expression régulière et `URI.getHost()` examinent sa syntaxe localement.

Les réponses API portent `Cache-Control: no-store` et les en-têtes de sécurité décrits
plus haut. Le filtre de protection plafonne le corps lu en mémoire (16 Kio par défaut)
sans le conserver, et le compteur de débit par adresse IP reste en mémoire sans être
journalisé. Les résultats enregistrés sont supprimés après 30 jours par défaut ; réduire
`RETENTION_JOURS` ou laisser `0` ne conviendra donc pas si vous voulez les conserver.

Les tests utilisent un marqueur fictif pour vérifier son absence des réponses et
de la sortie des journaux, y compris pour des entrées trop longues ou mal formées.
Un test relit aussi les deux tables et vérifie que ce marqueur n'y figure pas.

## Fichiers importants

```text
api/
  pom.xml                         Dépendances et version Java
  mvnw / mvnw.cmd                  Maven Wrapper
  src/main/java/ma/emsi/fraudexa/
    FraudexaApplication.java       Démarrage et planification de la purge
    analyse/                      Contrat HTTP, service, niveaux, entité et accès à la base
    analyse/PurgeAnalyses.java    Suppression quotidienne des résultats anciens
    modele/ModeleClient.java      Appel du service Python et repli
    statistiques/                 Totaux des analyses et des avis (une requête agrégée)
    securite/FiltreProtections.java  En-têtes de sécurité, plafond du corps, limitation de débit
    config/ConfigurationJson.java  Refus des conversions implicites en texte
    erreurs/GestionErreurs.java    Erreurs françaises sans données sensibles
    regles/                       Interface, sept règles, normalisation, lexiques
  src/main/resources/
    application.properties        Configuration, limites, rétention et confidentialité
    db/migration/                 V1 création des tables, V2 colonne de verrou optimiste
    static/index.html             Page web française
    static/styles.css             Mise en page et styles adaptatifs
    static/app.js                 Validation, appel API et affichage sûr
    static/favicon.svg            Icône locale
    regles/fr.properties          Expressions françaises
    regles/ar.properties          Expressions arabes
    regles/darija.properties       Darija en deux écritures
    regles/domaines.properties     Raccourcisseurs et marques
  src/test/java/ma/emsi/fraudexa/  Tests JUnit et API
  src/test/resources/config/      Base H2 en mémoire pour les tests
  tests/web/analyse.spec.js        Tests navigateur de la page
  playwright.config.js            Démarrage du JAR pour ces tests
  package.json                    Dépendances de test uniquement
modele/
  donnees/                        Phrases à trous, jeu de test manuel et SOURCES.md
  telecharger.py                  Téléchargement des deux jeux publics
  donnees_externes.py             Lecture, nettoyage et partage de ces jeux
  donnees.py                      Fabrication des messages d'entraînement
  normalisation.py                Réduction des variantes d'écriture
  entrainer.py                    Entraînement, évaluation, enregistrement
  evaluation.json                 Mesures du modèle seul
  service.py                      Service HTTP local
  comparer.py                     Mesure de l'application, avec ou sans modèle
  tests/                          Tests Python
docker-compose.yml                API, modèle et PostgreSQL ensemble
.github/workflows/ci.yml          Pipeline : sécurité, tests, qualité, images et déploiement
.github/workflows/retour.yml      Retour à la version précédente
infra/                            Terraform, Ansible et la commande unique fraudexa.sh
k8s/                              Kubernetes : dev, recette, prod et monitoring
docs/guide.md, docs/rapport.md    Guide DevOps, schéma et rapport
qualite/securite.sh               Gitleaks, Semgrep et Trivy
qualite/sonar.sh                  Analyse SonarQube et Quality Gate
sonar-project.properties          Fichiers analysés par SonarQube
LICENSE                            Licence MIT
.env.example                      Variables d'environnement documentées
```

## Branches et commits

| Branche | Rôle |
|---|---|
| `main` | Version stable. On n'y pousse jamais directement : seulement par pull request. |
| `develop` | Réunit le travail terminé avant de le passer dans `main`. |
| `feat/…`, `fix/…`, `docs/…` | Une branche courte par sujet, créée depuis `develop`. |

Le trajet d'une modification : `feat/sujet` → `develop` → pull request → `main`.

```bash
git switch develop
git switch -c feat/sujet
# modifier, tester (voir « Vérifier »), puis :
git commit -m "feat(api): ajouter une regle"
git push -u origin feat/sujet
```

Chaque message de commit suit la forme `type(partie): résumé`. Le résumé dit ce qui change.

| Type | Usage | Exemple du dépôt |
|---|---|---|
| `feat` | Nouvelle fonction | `feat(api): ajouter le mode COMPLET avec repli sur les regles` |
| `fix` | Correction | `fix: corriger les points faibles de detection, d'API et de livraison` |
| `docs` | Documentation | `docs: documenter le modele, son evaluation et l'architecture` |
| `merge` | Fusion de branches | `merge: integrer Docker et Compose dans develop` |

Les mots de passe restent dans `.env`, ignoré par Git. Seul `.env.example`, sans secret, est versionné.

## Vérifier

Exécuter `verify` avec les commandes ci-dessus. Maven compile, lance tous les
tests et construit le JAR exécutable. Les rapports réels sont produits dans
`api/target/surefire-reports/` (ce dossier n'est pas versionné).

La suite vérifie chaque règle dans les trois langues et les deux écritures de
la darija, la normalisation, les limites 29/30 et 59/60, le plafonnement à 100,
les messages légitimes difficiles, l'exemple imposé, les entrées invalides, les
erreurs françaises, la confidentialité des journaux et l'exposition d'Actuator.

Résultats obtenus au jalon 1, le 25 décembre 2026, sous Windows, avec Java 21.0.11
et `mvnw.cmd -B -ntp verify` : **107 tests, 0 échec, 0 erreur, 0 ignoré ; BUILD SUCCESS**.
Le JAR a aussi été lancé sur un port local temporaire : santé `UP`, exemple
imposé `200 / 60 / ELEVE / DEGRADE` avec trois raisons, message vide et trop long
`400`, `/actuator/env` `404`. Le texte fictif soumis était absent des réponses
et des journaux. Le processus de vérification a ensuite été arrêté.

Ces résultats vérifient le comportement programmé sur les cas de test ; ils ne
mesurent pas la précision de détection sur des arnaques réelles.

### Tests navigateur du jalon 2

Node.js 20 ou supérieur est nécessaire **uniquement pour ces tests**. La page
fonctionne sans Node.js. Playwright est fixé à la version 1.66.1 et ses dépendances
exactes sont conservées dans `package-lock.json`. Les navigateurs de test se
téléchargent une fois ; aucun compte ni API payante n'est requis.

Depuis `api/`, après `mvnw.cmd -B -ntp verify` (ou `./mvnw -B -ntp verify`) :

```powershell
# Windows ; JAVA_HOME doit toujours désigner le JDK 21.
npm.cmd ci
npx.cmd playwright install chromium
npm.cmd run test:web
```

```bash
# Linux / macOS
npm ci
npx playwright install chromium
npm run test:web
```

Sur Linux, les dépendances système du navigateur peuvent être nécessaires : voir
la [documentation Playwright](https://playwright.dev/docs/browsers#install-system-dependencies).
Les tests lancent et arrêtent eux-mêmes le JAR sur `127.0.0.1:18082`. Ce port de
test doit être libre ; `WEB_TEST_PORT` permet d'en choisir un autre. Aucun serveur
web supplémentaire n'est lancé. Le JAR de test reçoit des limites de débit élevées
(1 000 par minute) pour que les scénarios ne soient pas bloqués. Il faut reconstruire
le JAR après une modification du HTML, du CSS ou du JavaScript avant de relancer les
tests navigateur.

Chaque scénario s'exécute dans Chromium à 1440 × 1000 et à 390 × 844 pixels ; un
scénario vérifie aussi la largeur de 320 pixels. Les exemples utilisent la vraie
API Java. Les erreurs réseau, les réponses malformées, le délai et `COMPLET` sont
simulés pour vérifier l'interface ; le vrai modèle est désactivé dans ces tests.
Les captures de contrôle sont écrites dans `api/test-results/`, ignoré par Git.

Résultats obtenus au jalon 3 avec les correctifs, le 26 décembre 2026, sous Windows avec
Java 21.0.11 : **146 tests Java et 54 tests navigateur** (27 scénarios dans les deux
formats), **0 échec**. `mvnw.cmd -B -ntp verify` produit le JAR exécutable avec
**BUILD SUCCESS**. Les tests navigateur vérifient aussi l'absence d'erreur console sous
la politique de sécurité et le remplissage effectif de la jauge.

Résultats obtenus au jalon 4, le 26 décembre 2026, sur la même machine : **174 tests Java,
25 tests Python et 54 tests navigateur, 0 échec** (un test Python est ignoré sans les jeux publics). Les tests Java remplacent le modèle par un
faux service local (lent, arrêté, en erreur, réponses invalides) : ils ne nécessitent pas Python.
Les deux vrais services ont aussi été lancés ensemble, à la main : `COMPLET`, arrêt brutal du
modèle, analyses en `DEGRADE`, relance, retour en `COMPLET`, message absent des deux journaux.
Cet essai ne fait pas partie de la suite automatique.

Les tests couvrent en plus les liens en majuscules, les variantes de lettres arabes,
les faux positifs de marques (`notpaypal.example`, `myameli.example`), le refus `413`
d'un corps trop volumineux, la limitation de débit `429`, le conflit optimiste `409`,
les en-têtes de sécurité, la requête agrégée des statistiques et la purge des analyses
anciennes avec leurs signaux.

Les contrastes ont été mesurés séparément de 320 à 1440 pixels ; ils ne font pas
partie de la suite automatique. Aucun essai avec un lecteur d'écran réel n'a été fait.
Les mêmes tests s'exécutent sur GitHub à chaque push : voir [Pipeline](#pipeline).

Les tests utilisent H2 en mémoire et ne touchent pas à `api/data/`. Les 174 tests
Java ont aussi réussi sur PostgreSQL 17, dans un conteneur temporaire, avec les migrations V1
et V2 (26 décembre 2026). Pour refaire cet essai sur une base **réservée aux
tests** (ils y ajoutent des analyses) :

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://localhost:5432/fraudexa_tests'
$env:SPRING_DATASOURCE_USERNAME = 'fraudexa'
$env:SPRING_DATASOURCE_PASSWORD = 'le-mot-de-passe-choisi'
.\mvnw.cmd -B -ntp test
```

Avec les deux bases, une analyse et son avis ont été relus après l'arrêt brutal puis le
redémarrage de l'application.

Sous Windows, `verify` échoue avec `Unable to rename ... .jar` si l'application
tourne encore depuis `target/` : l'arrêter avec `Ctrl+C` avant de reconstruire.

## Pipeline

GitHub Actions lance `.github/workflows/ci.yml` à chaque push et à chaque pull request.
Une étape en échec arrête la suite : aucune image n'est alors publiée.

| Étape | Outil | Échoue si |
|---|---|---|
| Secrets | Gitleaks | un mot de passe ou une clé est dans l'historique Git |
| Code | Semgrep | un défaut de sécurité grave est trouvé dans le code |
| Dépendances | Trivy | une bibliothèque ou un Dockerfile a une faille critique |
| Tests Python | pytest | un test échoue ou la couverture est sous 80 % |
| Tests Java et page web | JUnit, JaCoCo, Playwright | un test échoue ou la couverture est sous 80 % |
| Qualité | SonarQube | la Quality Gate est rouge |
| Images | Docker, Trivy | l'image contient une faille critique |
| Déploiement | Kubernetes | la nouvelle version ne démarre pas (retour automatique à la précédente) |

Le déploiement est inactif tant que la variable `DOMAINE` n'existe pas dans GitHub : voir le [guide DevOps](docs/guide.md).

Les tests Java passent sur PostgreSQL 17, puis sur H2. Depuis `develop` et `main`, les images
contrôlées sont publiées dans le registre GitHub, avec le SHA du commit comme version :
`ghcr.io/oussamaboukenze/fraudexa-api:<sha>` et `ghcr.io/oussamaboukenze/fraudexa-modele:<sha>`.

Les contrôles se lancent aussi sur un poste, avec Docker et Bash (Git Bash sous Windows) :

```bash
bash qualite/securite.sh secrets
bash qualite/securite.sh sast
bash qualite/securite.sh dependances   # après une compilation Maven
bash qualite/securite.sh image fraudexa-api:local
bash qualite/sonar.sh   # après les tests Java et Python avec couverture
```

Avant SonarQube, dans `api/` : `mvnw verify`. Puis dans `modele/` : `python -m coverage run entrainer.py` et
`python -m pytest --cov --cov-append --cov-report=xml`. SonarQube tourne dans un conteneur temporaire : il n'y a pas de compte à créer. Sa Quality Gate juge
tout le code, pas seulement le code nouveau : couverture d'au moins 80 %, 3 % de lignes
dupliquées au plus, et note A en fiabilité, sécurité et maintenabilité.

## Licence

Projet publié sous **licence MIT** (voir `LICENSE`).
