# Rapport du projet DevOps Fraudexa

## 1. Le projet

Fraudexa analyse un message suspect en français, arabe ou darija et donne un score, des raisons et un conseil.
L'application a trois services : une API Spring Boot avec sa page web, un modèle Python et une base PostgreSQL.

Le projet DevOps consiste à livrer cette application automatiquement, à la sécuriser et à la surveiller.

## 2. Les choix

| Besoin | Choix | Pourquoi |
| --- | --- | --- |
| Pipeline | GitHub Actions | déjà intégré au dépôt, rien à installer |
| Images | Docker, registre GitHub | une image par service, versionnée par le SHA du commit |
| Orchestration | Kubernetes avec K3s | un vrai Kubernetes qui tient sur une seule machine |
| Environnements | Kustomize | une base commune, et seulement les différences pour dev, recette et prod |
| Cloud | Azure (région Danemark) | offre étudiante gratuite, régions limitées |
| Infrastructure | Terraform | crée le réseau, la machine et le disque, et peut tout détruire |
| Configuration | Ansible | installe K3s et l'application, sans rien refaire si c'est déjà en place |
| Métriques et alertes | Prometheus, Grafana, Alertmanager | les outils demandés par le cahier des charges |
| Journaux | Loki | plus léger qu'ELK |

Une seule machine suffit pour ce projet et limite le coût. Sa limite : si elle s'arrête, tout s'arrête.
Pour une vraie production, il faudrait au moins trois machines et une sauvegarde de la base.

## 3. Le chemin d'une version

1. Je pousse mon code sur GitHub.
2. Le pipeline cherche les secrets et les failles, puis lance les tests et le contrôle de qualité.
3. Si tout est bon, il construit les images, les analyse et les publie.
4. `develop` est déployée dans `dev`, et `main` dans `recette`.
5. Après mon accord dans GitHub, la même image est déployée dans `prod`.
6. Si la nouvelle version ne démarre pas, la précédente revient toute seule.

## 4. Résultats mesurés

J'ai fait ces essais le 26 décembre 2026 sur un cluster K3s local, dans Docker.

| Exigence | Essai | Résultat |
| --- | --- | --- |
| Trois environnements isolés | `dev` appelle la base de `prod` | refusé |
| Montée en charge (HPA) | 148 000 requêtes en 50 secondes | de 1 à 3 copies, automatiquement |
| Données conservées | suppression du conteneur de la base | l'analyse enregistrée est toujours là |
| Déploiement sans coupure | nouvelle version pendant un trafic continu | 87 requêtes sur 87 réussies |
| Retour arrière en moins de 5 minutes | `k8s/retour.sh` avec le compte du pipeline | 12 secondes |
| Version défectueuse | image qui n'existe pas en `prod` | retour automatique, site toujours en ligne |
| Installation par Ansible | machine Ubuntu vide | tout est installé en 61 secondes, images déjà téléchargées |
| Ansible idempotent | deuxième lancement | 0 changement |
| Trois alertes | API arrêtée, base arrêtée, modèle bloqué | alertes reçues en moins de 2 minutes 30 |
| Réponse sous 300 ms | trafic normal | environ 8 ms en moyenne |
| Moindre privilège | le compte du pipeline lit les secrets | refusé |

![Tableau de bord en temps normal](preuves/grafana.png)

![Tableau de bord pendant les pannes](preuves/grafana-pannes.png)

Les alertes reçues sont dans [`preuves/alertes.txt`](preuves/alertes.txt). Pendant l'essai local, un petit serveur remplaçait Slack.

Le même jour, j'ai refait le chemin complet sur le serveur Azure, depuis GitHub :

| Exigence | Essai | Résultat |
| --- | --- | --- |
| Déploiement automatique | fusion de `develop` dans `main` | nouvelle version en ligne dans `recette` |
| Version dangereuse bloquée | branche d'essai avec un test faux et une bibliothèque vulnérable | pipeline arrêté, aucune image ni déploiement |
| Validation manuelle | accord demandé avant `prod` | `prod` mise à jour après mon accord |
| Pipeline complet | du commit à la production | 16 minutes 47, attente de l'accord comprise |
| Retour arrière en moins de 5 minutes | bouton « Retour arrière » sur `dev` | 33 secondes, site toujours en ligne |
| Panne détectée en moins de 5 minutes | API de `dev` arrêtée | alerte envoyée à Slack en 88 secondes |
| Environnement détruit | `fraudexa.sh detruire` | 8 ressources supprimées en 3 minutes 7 |
| Environnement recréé en une commande | `fraudexa.sh creer` | commande finie en 6 minutes 43, sites en ligne après 10 minutes |
| Environnements isolés | connexion de `dev` et `recette` vers la base de `prod` | refusée |

![Pipeline arrêté par un test faux et une faille critique](preuves/pipeline-bloque.jpg)

![GitHub attend mon accord avant la production](preuves/validation-prod.jpg)

![Pipeline terminé jusqu'à la production](preuves/pipeline-prod.jpg)

![Retour arrière lancé depuis GitHub](preuves/retour-arriere.jpg)

![Alerte reçue dans Slack, puis fin d'alerte](preuves/slack.png)

La création du serveur est dans [`preuves/azure.txt`](preuves/azure.txt).

## 5. Sécurité

- Gitleaks, Semgrep et Trivy bloquent la livraison s'ils trouvent un secret ou une faille critique.
- Les mots de passe sont créés au hasard sur le serveur et chiffrés par Kubernetes. Ils ne sont jamais dans Git.
- Les conteneurs ne sont pas administrateurs, n'ont aucun droit supplémentaire et leur disque est en lecture seule.
- Le réseau est fermé par défaut ; j'ouvre seulement les chemins nécessaires.
- Le compte du pipeline peut seulement changer la version de l'application, dans un seul environnement.
- Les visiteurs passent par HTTPS, avec un certificat Let's Encrypt.

Il reste deux limites. À l'intérieur du cluster, les services se parlent en HTTP, protégés par les règles réseau.
Les images contiennent des failles « élevées » de leur système Linux, mais aucune faille critique.

## 6. Ce qui reste

- Mesurer la disponibilité de 99,5 % sur plusieurs jours.

Le guide d'installation et le schéma d'architecture sont dans [`guide.md`](guide.md).
