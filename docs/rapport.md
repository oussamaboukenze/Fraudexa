# Rapport du projet DevOps Fraudexa

## 1. Le projet

Fraudexa analyse un message suspect en français, arabe ou darija et donne un score, des raisons et un conseil.
L'application a trois services : une API Spring Boot avec sa page web, un modèle Python et une base PostgreSQL.

Le but du projet est de livrer cette application automatiquement, de façon sûre, et de la surveiller.

## 2. Les choix

| Besoin | Choix | Pourquoi |
| --- | --- | --- |
| Pipeline | GitHub Actions | déjà intégré au dépôt, rien à installer |
| Images | Docker, registre GitHub | une image par service, versionnée par le SHA du commit |
| Orchestration | Kubernetes avec K3s | un vrai Kubernetes qui tient sur une seule machine |
| Environnements | Kustomize | une base commune, et seulement les différences pour dev, recette et prod |
| Cloud | Azure | offre étudiante gratuite |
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

Ces essais ont été faits le 26 décembre 2026 sur un cluster K3s local, dans Docker.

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

## 5. Sécurité

- **Pipeline :** Gitleaks, Semgrep et Trivy bloquent la livraison si un secret ou une faille critique est trouvé.
- **Secrets :** créés au hasard sur le serveur, chiffrés par Kubernetes, jamais dans Git.
- **Conteneurs :** jamais administrateurs, disque en lecture seule, aucun droit supplémentaire.
- **Réseau :** tout est fermé, puis seuls les chemins nécessaires sont ouverts.
- **Droits :** le compte du pipeline change la version de l'application dans un seul environnement, et rien d'autre.
- **HTTPS :** les visiteurs passent par HTTPS, avec un certificat Let's Encrypt sur le serveur.

Limites connues : à l'intérieur du cluster, les services se parlent en HTTP, protégés par les règles réseau.
Les images contiennent des failles « élevées » de leur système Linux, mais aucune faille critique.

## 6. Ce qui reste

- Créer le compte Azure, puis lancer `infra/fraudexa.sh creer`. Le code Terraform est valide, mais il n'a pas encore été lancé sur Azure.
- Relier GitHub au serveur et montrer un déploiement complet jusqu'à la production.
- Mesurer la disponibilité de 99,5 % sur plusieurs jours.

Le guide d'installation et le schéma d'architecture sont dans [`guide.md`](guide.md).
