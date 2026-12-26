#!/usr/bin/env bash
# Applique un dossier de k8s/ seulement s'il diffère de ce qui tourne.
#   appliquer.sh <dossier> <domaine>
set -euo pipefail
export KUBECONFIG=/etc/rancher/k3s/k3s.yaml
kubectl kustomize "/opt/fraudexa/k8s/$1" | sed "s/fraudexa\.localhost/$2/" > "/tmp/$1.yaml"

# La version en ligne est choisie par le pipeline : on la garde.
version=$(kubectl -n "$1" get deployment api -o jsonpath='{.spec.template.spec.containers[0].image}' 2>/dev/null | cut -d: -f2 || true)
[ -z "$version" ] || sed -i -E "s#(ghcr.io/oussamaboukenze/fraudexa-[a-z]+):[0-9a-f]+#\1:$version#" "/tmp/$1.yaml"

if ! kubectl diff -f "/tmp/$1.yaml" > /dev/null 2>&1; then
  kubectl apply -f "/tmp/$1.yaml"
  echo CHANGE
fi
