"""Mesure l'application entière sur les jeux de test : python comparer.py [http://127.0.0.1:8080]

Lancer l'API avec LIMITE_ANALYSES_PAR_MINUTE=0 et une base de test : chaque message crée une analyse.
Avec le service Python arrêté, on mesure les règles seules ; avec le service démarré, le mode COMPLET.
"""
import json
import sys
from collections import Counter
from urllib.request import Request, urlopen

import donnees_externes
from donnees import lire_test_manuel
from entrainer import mesurer_par_langue


def analyser(url, texte):
    corps = json.dumps({"message": texte}).encode()
    with urlopen(Request(f"{url}/api/analyses", corps, {"Content-Type": "application/json"}), timeout=15) as reponse:
        return json.load(reponse)


def main():
    url = sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8080"
    jeux = {"test_manuel": lire_test_manuel()}
    if donnees_externes.disponibles():
        # Un message réservé sur cinq suffit et garde la mesure courte.
        jeux["dialogues_darija"] = donnees_externes.partager(donnees_externes.lire_dialogues())[1][::5]
        jeux["sms_arabes_ordinaires"] = donnees_externes.partager(donnees_externes.lire_sms_arabes())[1][::5]
        jeux["publicites_arabes"] = donnees_externes.partager(donnees_externes.lire_sms_arabes("spam"))[1][::5]
    for nom, messages in jeux.items():
        resultats = [analyser(url, message.texte) for message in messages]
        # Une alerte est un niveau SUSPECT ou ELEVE, c'est-à-dire ce que voit l'utilisateur.
        alertes = [float(resultat["niveau"] != "FAIBLE") for resultat in resultats]
        print(nom, dict(Counter(resultat["mode"] for resultat in resultats)))
        if any(message.arnaque for message in messages):
            print(json.dumps(mesurer_par_langue(messages, alertes), ensure_ascii=False, indent=2))
        else:
            print(f"  {len(messages)} messages, part d'alertes : {sum(alertes) / len(messages):.3f}")


if __name__ == "__main__":
    main()
