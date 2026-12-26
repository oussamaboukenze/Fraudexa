#!/usr/bin/env bash
# Crée ou détruit tout l'environnement en une commande. Il faut seulement Docker.
#   bash infra/fraudexa.sh creer
#   bash infra/fraudexa.sh detruire
# Facultatif : REGION (région Azure), TF_VAR_taille (machine), SLACK_URL (alertes).
set -euo pipefail
cd "$(dirname "$0")"

# Sur le PC : se relancer dans la boîte à outils. Le volume garde la connexion Azure et la clé SSH.
if [ -z "${BOITE:-}" ]; then
  export MSYS_NO_PATHCONV=1
  # Si Internet coupe pendant la construction, on reprend la boîte à outils déjà construite.
  docker build -q -t fraudexa-infra . > /dev/null || docker image inspect fraudexa-infra > /dev/null
  exec docker run --rm -i $([ -t 0 ] && echo -t) --dns 1.1.1.1 --dns 8.8.8.8 -e BOITE=1 -e SLACK_URL -e REGION -e TF_VAR_taille -v "$(cd .. && pwd -W 2>/dev/null || pwd):/projet" \
    -v fraudexa-infra:/root fraudexa-infra bash fraudexa.sh "${1:-}"
fi

REGION=${REGION:-denmarkeast}
az account show > /dev/null 2>&1 || az login --use-device-code > /dev/null
export ARM_SUBSCRIPTION_ID=$(az account show --query id -o tsv)
[ -f ~/.ssh/id_ed25519 ] || ssh-keygen -q -t ed25519 -N '' -f ~/.ssh/id_ed25519

# Rangement de l'état Terraform, créé une seule fois. Azure le verrouille pendant chaque modification.
for S in Storage Compute Network; do az provider register -n Microsoft.$S --wait; done
STOCKAGE=fraudexa$(echo "$ARM_SUBSCRIPTION_ID" | sha256sum | cut -c1-12)
az group create -n fraudexa-etat -l "$REGION" -o none
az storage account show -n "$STOCKAGE" -g fraudexa-etat -o none 2>/dev/null ||
  az storage account create -n "$STOCKAGE" -g fraudexa-etat -l "$REGION" --sku Standard_LRS \
    --min-tls-version TLS1_2 --allow-blob-public-access false -o none
az storage container create -n etat --account-name "$STOCKAGE" --auth-mode key -o none 2>/dev/null

tf() { terraform -chdir=terraform "$@"; }
export TF_VAR_region=$REGION TF_VAR_cle_ssh=$(cat ~/.ssh/id_ed25519.pub) TF_VAR_mon_adresse=$(curl -fsS https://api.ipify.org)
tf init -input=false -reconfigure -backend-config=resource_group_name=fraudexa-etat -backend-config=storage_account_name="$STOCKAGE" > /dev/null

case "${1:-}" in
  creer)
    tf apply -auto-approve -input=false
    ADRESSE=$(tf output -raw adresse)
    mkdir -p acces
    until ssh -o StrictHostKeyChecking=accept-new -o ConnectTimeout=5 "fraudexa@$ADRESSE" true 2>/dev/null; do sleep 5; done
    ansible-playbook -i "serveur," -e "ansible_host=$ADRESSE ansible_user=fraudexa" \
      -e "slack=${SLACK_URL:-}" ansible/site.yml
    echo "Application : https://recette.$ADRESSE.nip.io et https://prod.$ADRESSE.nip.io"
    echo "Grafana     : https://grafana.$ADRESSE.nip.io (compte admin, mot de passe dans infra/acces/grafana.txt)" ;;
  detruire)
    tf destroy -auto-approve -input=false
    rm -f ~/.ssh/known_hosts ;;
  *) echo "Usage : bash infra/fraudexa.sh creer | detruire" >&2; exit 2 ;;
esac
