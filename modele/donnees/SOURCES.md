# Sources des données

| Données | Auteurs | Licence | Usage ici |
| --- | --- | --- | --- |
| `gabarits.txt`, `test_manuel.csv` | Projet Fraudexa, messages fictifs | MIT | Entraînement ; test |
| [Arabic SMS Spam Dataset](https://doi.org/10.5281/zenodo.24934692) | Mohamed Ahmed Saad, Mohamed Aborizka, Menna Kamel, Ahmed Dahroug | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.fr) | 1 500 SMS ordinaires (`ham`) : entraînement et test ; 1 500 SMS `spam` : test seulement |
| [VISH-DARIJA-TTS](https://doi.org/10.5281/zenodo.20039126) | Yasser Hmimou, Nada Jabel, Soufiane Ameur, Mohamed Tabaa | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.fr) | Textes des 3 400 dialogues : entraînement et test |

Les deux jeux publics ne sont pas copiés dans le dépôt. `python telecharger.py` les place dans
`donnees/externes/` et vérifie leur empreinte SHA-256.

## Modifications

- **VISH-DARIJA-TTS** : version `public` (sans données sensibles), sans l'audio. Seules les phrases
  de l'appelant sont gardées, réunies en un message de 1 000 caractères au plus. Les étiquettes
  comme `[PERSON_NAME]`, certains signes et les tirets internes sont retirés : ils apparaissaient presque
  d'un seul côté et auraient trahi la réponse. Les textes identiques sont comptés une fois.
- **Arabic SMS Spam** : doublons et messages de moins de 15 caractères écartés, puis choix fixe de 1 500.

## Limites

- Les SMS arabes sont réels, mais viennent d'Égypte. Leur étiquette `spam` désigne surtout de la
  publicité, pas des arnaques : elle ne sert donc jamais d'exemple d'arnaque.
- Les dialogues en darija sont synthétiques et imitent des appels téléphoniques, pas des SMS.
- Aucun jeu ouvert de vraies arnaques par SMS en français ou en darija n'a été trouvé.
