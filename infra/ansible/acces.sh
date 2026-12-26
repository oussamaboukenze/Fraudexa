#!/usr/bin/env bash
# Écrit l'accès Kubernetes du compte « pipeline » d'un environnement.
#   acces.sh <environnement> <adresse du serveur>
set -euo pipefail
export KUBECONFIG=/etc/rancher/k3s/k3s.yaml
lire() { kubectl -n "$1" get secret pipeline -o jsonpath="{.data.$2}"; }
cat <<FIN
apiVersion: v1
kind: Config
current-context: pipeline
clusters: [{name: k3s, cluster: {server: "https://$2:6443", certificate-authority-data: $(lire "$1" 'ca\.crt')}}]
users: [{name: pipeline, user: {token: $(lire "$1" token | base64 -d)}}]
contexts: [{name: pipeline, context: {cluster: k3s, user: pipeline, namespace: $1}}]
FIN
