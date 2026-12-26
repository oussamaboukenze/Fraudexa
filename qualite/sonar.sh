#!/usr/bin/env bash
# Analyse SonarQube avec un serveur temporaire : aucun compte à créer.
# Avant : tests Java (JAR et jacoco.xml) et tests Python (coverage.xml). Échoue si la Quality Gate échoue.
#   bash qualite/sonar.sh            supprime le serveur à la fin
#   GARDER=1 bash qualite/sonar.sh   le garde ouvert sur http://localhost:9000 (admin / admin)
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1
RACINE=$(pwd -W 2>/dev/null || pwd)
SONARQUBE=sonarqube:26.12.0.136340-community@sha256:823d10b1fb7b1524c9abd339f13caefbe52a5d1e26f5b3d436099b0aa7e941dc
SCANNER=sonarsource/sonar-scanner-cli:12.5@sha256:8bb84373f00346f9a579adb7ccb2999f8cd050ab7167fa9ae08a16069de03c84
URL=http://127.0.0.1:9000

nettoyer() { [ -n "${GARDER:-}" ] || { docker rm -fv fraudexa-sonar; docker network rm fraudexa-sonar; } >/dev/null 2>&1 || true; }
# Compte par défaut d'un serveur temporaire, joignable seulement depuis cette machine : ce n'est pas un secret.
api() { curl -fsS -u admin:admin "$URL/api/$1" "${@:2}"; } # gitleaks:allow

rm -rf api/target/sonar && mkdir -p api/target/sonar
unzip -q api/target/fraudexa-*.jar 'BOOT-INF/*' -d api/target/sonar
# Dans le conteneur, le projet est dans /usr/src.
sed 's#<source>.*</source>#<source>/usr/src/modele</source>#' modele/coverage.xml > api/target/sonar/coverage-python.xml

trap nettoyer EXIT
docker network create fraudexa-sonar >/dev/null
docker run -d --name fraudexa-sonar --network fraudexa-sonar -p 127.0.0.1:9000:9000 \
  -e SONAR_ES_BOOTSTRAP_CHECKS_DISABLE=true "$SONARQUBE" >/dev/null
echo "Démarrage de SonarQube..."
for _ in $(seq 90); do
  curl -fsS "$URL/api/system/status" 2>/dev/null | grep -q '"status":"UP"' && break
  sleep 2
done

# La Quality Gate par défaut ne juge que le code nouveau ; sur un serveur neuf, elle passerait toujours.
# Celle-ci juge tout le code. Note 1 = A, 2 = B... : 1 veut dire « aucun problème notable ».
api qualitygates/create --data-urlencode name=Fraudexa >/dev/null
for id in $(api "qualitygates/show?name=Fraudexa" | grep -oE '"id":"[^"]+","metric"' | cut -d'"' -f4); do
  api qualitygates/delete_condition --data-urlencode "id=$id"
done
condition() { api qualitygates/create_condition --data-urlencode gateName=Fraudexa -d "metric=$1&op=$2&error=$3" >/dev/null; }
condition coverage LT 80
condition duplicated_lines_density GT 3
condition reliability_rating GT 1
condition security_rating GT 1
condition sqale_rating GT 1
api qualitygates/set_as_default --data-urlencode name=Fraudexa

JETON=$(api user_tokens/generate -d name=analyse | grep -oE '"token":"[^"]+"' | cut -d'"' -f4)
CODE=0
docker run --rm --network fraudexa-sonar -v "$RACINE:/usr/src:ro" \
  -e SONAR_HOST_URL=http://fraudexa-sonar:9000 -e SONAR_TOKEN="$JETON" "$SCANNER" \
  -Dsonar.working.directory=/tmp/scanner -Dsonar.qualitygate.wait=true -Dsonar.qualitygate.timeout=180 || CODE=$?

RAPPORT=api/target/sonar/rapport
api "qualitygates/project_status?projectKey=fraudexa" > "$RAPPORT-gate.json"
api "issues/search?components=fraudexa&resolved=false&ps=500" > "$RAPPORT-problemes.json"
api "measures/component?component=fraudexa&metricKeys=ncloc,coverage,duplicated_lines_density,bugs,vulnerabilities,code_smells,security_hotspots,reliability_rating,security_rating,sqale_rating" > "$RAPPORT-mesures.json"
{
  echo "### SonarQube"
  grep -oE '"projectStatus":\{"status":"[A-Z]+"' "$RAPPORT-gate.json" | sed -E 's/.*"([A-Z]+)"$/Quality Gate : **\1**/'
  echo; echo "| Mesure | Valeur |"; echo "| --- | ---: |"
  grep -oE '"metric":"[^"]+","value":"[^"]+"' "$RAPPORT-mesures.json" | sed -E 's/"metric":"([^"]+)","value":"([^"]+)"/| \1 | \2 |/'
} | tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"
exit "$CODE"
