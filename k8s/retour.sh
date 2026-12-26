#!/usr/bin/env bash
# Retour arrière : remet la version précédente de l'API et du modèle.
#   bash k8s/retour.sh <dev|recette|prod>
set -euo pipefail
for service in modele api; do kubectl -n "$1" rollout undo "deployment/$service"; done
for service in modele api; do kubectl -n "$1" rollout status "deployment/$service" --timeout=180s; done
