# Guide DevOps de Fraudexa

## 1. Architecture

```mermaid
flowchart LR
  dev([Développeur]) -->|git push| gh[GitHub Actions<br/>tests, sécurité, images]
  gh -->|images| reg[(Registre GHCR)]
  gh -->|déploiement| k3s
  tf[Terraform] -->|réseau, machine, disque| azure
  ans[Ansible] -->|K3s et réglages| azure
  user([Visiteur]) -->|HTTPS| ing
  subgraph azure[Serveur Azure]
    subgraph k3s[Kubernetes K3s]
      ing[Ingress Traefik] --> env
      subgraph env[dev, recette, prod : trois espaces isolés]
        api[API Spring Boot] --> modele[Modèle Python]
        api --> db[(PostgreSQL)]
      end
      subgraph mon[monitoring]
        prom[Prometheus] --> graf[Grafana]
        loki[Loki] --> graf
        prom --> am[Alertmanager]
      end
    end
  end
  reg --> env
  env -->|métriques| prom
  env -->|journaux| loki
  am -->|alertes| slack([Slack])
```

| Dossier | Rôle |
| --- | --- |
| `infra/terraform/` | Crée le réseau, le pare-feu, la machine et son disque |
| `infra/ansible/` | Installe Kubernetes et y met l'application et le monitoring |
| `k8s/base/` | Décrit l'application : API, modèle, base, HTTPS, réseau, droits |
| `k8s/dev`, `recette`, `prod` | Ce qui change d'un environnement à l'autre |
| `k8s/monitoring/` | Prometheus, Grafana, Loki et les trois alertes |
| `.github/workflows/` | Pipeline (`ci.yml`) et retour arrière (`retour.yml`) |

## 2. Préparer (une seule fois)

1. Installer Docker. Terraform, Ansible et Azure CLI sont déjà dans la boîte à outils du projet.
2. Ouvrir un compte [Azure for Students](https://azure.microsoft.com/free/students) et y créer une alerte de budget.
3. Dans Slack, créer un « Incoming Webhook » : c'est l'adresse qui recevra les alertes.

## 3. Créer le serveur : une seule commande

Dans PowerShell, à la racine du projet :

```powershell
$env:SLACK_URL = 'adresse du webhook Slack'
```

```powershell
& 'C:\Program Files\Git\bin\bash.exe' infra/fraudexa.sh creer
```

La commande demande la connexion à Azure, crée le serveur, installe tout, puis affiche les adresses.
La relancer ne change rien si tout est déjà en place.

Azure for Students n'autorise que quelques régions. Le projet utilise `denmarkeast`. En cas de refus, choisir une autre région avec `$env:REGION`.

Pour tout détruire et arrêter les frais :

```powershell
& 'C:\Program Files\Git\bin\bash.exe' infra/fraudexa.sh detruire
```

La destruction efface aussi les bases de données. L'état Terraform reste dans Azure, dans le groupe `fraudexa-etat`.

## 4. Relier GitHub au serveur

Dans le dépôt GitHub, onglet **Settings** :

1. **Environments** : créer `dev`, `recette` et `prod`.
2. Dans chacun, ajouter le secret `KUBECONFIG` avec le contenu de `infra/acces/<environnement>.yaml`.
3. Dans `prod`, cocher **Required reviewers** et se choisir : la production attend cet accord.
4. **Secrets and variables > Actions > Variables** : ajouter `DOMAINE`, par exemple `20.1.2.3.nip.io`.

Après une nouvelle création du serveur, refaire les points 2 et 4 : l'adresse et les accès ont changé.
Le serveur démarre avec la version écrite dans `k8s/base/kustomization.yaml`. La prochaine livraison y met la plus récente.

## 5. Livrer une version

| Action | Résultat |
| --- | --- |
| Pousser sur `develop` | Déploiement automatique dans `dev` |
| Fusionner dans `main` | Déploiement automatique dans `recette` |
| Accepter dans GitHub Actions | Déploiement dans `prod` |

Si la nouvelle version ne démarre pas, `k8s/deployer.sh` remet la précédente tout seul : ne pas lancer en plus le retour arrière.

## 6. Revenir en arrière

Dans GitHub : **Actions > Retour arrière > Run workflow**, puis choisir l'environnement.
Kubernetes garde les cinq dernières versions et remet la précédente sans coupure.
La base de données n'est pas modifiée par ce retour.

## 7. Surveiller

Grafana est à l'adresse `https://grafana.<DOMAINE>`. Le compte est `admin`, le mot de passe est dans `infra/acces/grafana.txt`.
Le tableau **Fraudexa** montre la disponibilité, le temps de réponse, les erreurs, le processeur, la mémoire et les journaux.

| Alerte | Se déclenche quand | Que faire |
| --- | --- | --- |
| `ApiArretee` | aucune copie de l'API ne répond depuis 1 minute | lire les journaux, puis revenir en arrière |
| `TropErreurs` | plus de 5 % des requêtes échouent depuis 1 minute | lire les journaux de l'API et de la base |
| `ReponseLente` | la réponse moyenne dépasse 300 ms depuis 1 minute | regarder le processeur et le nombre de copies |

## 8. Sécurité

- Aucun mot de passe dans Git : Ansible les crée au hasard sur le serveur, dans des Secrets Kubernetes chiffrés.
- Les conteneurs ne sont jamais administrateurs, et leur disque est en lecture seule.
- Le réseau est fermé par défaut : seule l'API joint le modèle et la base, et `dev` ne joint pas `prod`.
- Le compte du pipeline peut seulement changer la version de l'application dans son environnement.
- Le site est en HTTPS avec un certificat Let's Encrypt. SSH n'est ouvert qu'à l'adresse de l'administrateur.
