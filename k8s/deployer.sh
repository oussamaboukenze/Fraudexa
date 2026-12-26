#!/usr/bin/env bash
# Met une version en ligne, et revient seul à la précédente si elle ne démarre pas.
#   bash k8s/deployer.sh <dev|recette|prod> <SHA du commit>
set -euo pipefail
ENV=$1 VERSION=$2 IMAGES=ghcr.io/oussamaboukenze/fraudexa

for service in modele api; do
  kubectl -n "$ENV" set image "deployment/$service" "$service=$IMAGES-$service:$VERSION"
done
for service in modele api; do
  if ! kubectl -n "$ENV" rollout status "deployment/$service" --timeout=180s; then
    echo "Échec : retour à la version précédente." >&2
    bash "$(dirname "$0")/retour.sh" "$ENV"
    exit 1
  fi
done
