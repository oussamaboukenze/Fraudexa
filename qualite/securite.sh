#!/usr/bin/env bash
# Contrôles de sécurité, identiques sur un poste et dans la CI. Chacun échoue s'il trouve un problème bloquant.
#   bash qualite/securite.sh secrets | sast | dependances | image <nom>
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1
RACINE=$(pwd -W 2>/dev/null || pwd)  # Chemin Windows sous Git Bash, chemin normal ailleurs.

# Versions et empreintes fixes : un outil modifié chez son éditeur ne serait pas exécuté.
GITLEAKS=zricethezav/gitleaks:v8.30.1@sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f
SEMGREP=semgrep/semgrep:1.190.0@sha256:7addb2e70ff1a67e571b3b5ace219c6148b3cb0ba533008a6e1cf5d6ef164402
TRIVY=aquasec/trivy:0.77.0@sha256:6c905f47039ccead7e05e9c452b9a880e02d5a410d7eb6b70fa71fd9f7f54a36

# Bibliothèques déjà téléchargées par Maven : Trivy les lit ici, car Maven Central refuse trop de requêtes.
mkdir -p "$HOME/.m2/repository"
MAVEN=$(cd "$HOME/.m2" && { pwd -W 2>/dev/null || pwd; })

trivy() {
  docker run --rm -v "$RACINE:/projet:ro" -v fraudexa-trivy:/root/.cache/trivy -v "$MAVEN:/root/.m2:ro" \
    -v /var/run/docker.sock:/var/run/docker.sock -w /projet "$TRIVY" "$@"
}

case "${1:-}" in
  secrets)      # Tout l'historique Git, pas seulement les fichiers actuels.
    docker run --rm -v "$RACINE:/projet:ro" "$GITLEAKS" git /projet --no-banner --redact ;;
  sast)         # Défauts de sécurité dans le code source.
    docker run --rm -v "$RACINE:/projet:ro" -w /projet "$SEMGREP" semgrep scan --metrics off \
      --config p/default --severity ERROR --error \
      --exclude .venv --exclude node_modules --exclude target --exclude externes . ;;
  dependances)  # Bibliothèques Java, Python et npm, et réglages des Dockerfiles. Avant : mvnw dependency:resolve.
    trivy fs --offline-scan --scanners vuln,misconfig --severity HIGH,CRITICAL --skip-dirs '**/.venv,**/node_modules,**/target,.tools' \
      --no-progress .
    trivy fs --offline-scan --scanners vuln,misconfig --severity CRITICAL --skip-dirs '**/.venv,**/node_modules,**/target,.tools' \
      --no-progress --quiet --exit-code 1 . ;;
  image)        # Système et bibliothèques réellement livrés.
    trivy image --scanners vuln --severity HIGH,CRITICAL --no-progress "$2"
    trivy image --scanners vuln --severity CRITICAL --no-progress --quiet --exit-code 1 "$2" ;;
  *) echo "Usage : $0 secrets | sast | dependances | image <nom>" >&2; exit 2 ;;
esac
