"""Entraîne le modèle, l'évalue et l'enregistre : python entrainer.py"""
import hashlib
import json
from collections import Counter
from pathlib import Path

import joblib
import sklearn
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import confusion_matrix
from sklearn.model_selection import StratifiedGroupKFold, cross_val_predict
from sklearn.pipeline import make_pipeline

import donnees_externes
from donnees import GRAINE, generer, lire_test_manuel
from normalisation import normaliser

DOSSIER = Path(__file__).parent
FICHIER_MODELE = DOSSIER / "artefacts" / "modele.joblib"
FICHIER_EVALUATION = DOSSIER / "evaluation.json"
SEUIL = 0.5
# Importance de chaque source, choisie par validation croisée. Les SMS arabes ordinaires pèsent peu :
# ils évitent des fausses alertes, mais trop nombreux ils feraient manquer des arnaques en arabe.
IMPORTANCE = {"gabarits": 1, "dialogues": 1, "sms": 0.12}


def creer_modele():
    # Morceaux de 3 à 5 caractères : « khless » et « khelles » restent proches malgré l'orthographe.
    return make_pipeline(
        TfidfVectorizer(preprocessor=normaliser, analyzer="char_wb", ngram_range=(3, 5), min_df=2, sublinear_tf=True),
        LogisticRegression(alpha=0.1, max_iter=1000))


def calculer_poids(messages):
    """Chaque groupe pèse autant dans sa source, et chaque source selon son IMPORTANCE."""
    tailles = Counter(message.gabarit for message in messages)
    groupes = Counter((source, arnaque) for source, arnaque, _ in
                      {(message.source, message.arnaque, message.gabarit) for message in messages})
    reference = groupes["gabarits", 1]
    return [IMPORTANCE[m.source] * reference / groupes[m.source, m.arnaque] / tailles[m.gabarit] for m in messages]


def entrainer(messages):
    return creer_modele().fit([m.texte for m in messages], [m.arnaque for m in messages],
                              logisticregression__sample_weight=calculer_poids(messages))


def mesurer(messages, probabilites):
    """Précision : part de vraies arnaques parmi les alertes. Rappel : part des arnaques trouvées."""
    attendu = [message.arnaque for message in messages]
    prevu = [int(probabilite >= SEUIL) for probabilite in probabilites]
    vrais_negatifs, fausses_alertes, manquees, trouvees = (
        int(n) for n in confusion_matrix(attendu, prevu, labels=[0, 1]).ravel())
    alertes, arnaques = trouvees + fausses_alertes, trouvees + manquees
    return {
        "messages": len(messages),
        "exactitude": round((trouvees + vrais_negatifs) / len(messages), 3),
        "precision": round(trouvees / alertes, 3) if alertes else None,
        "rappel": round(trouvees / arnaques, 3) if arnaques else None,
        "fausses_alertes": fausses_alertes,
        "arnaques_manquees": manquees,
    }


def mesurer_par_langue(messages, probabilites):
    rapport = {"total": mesurer(messages, probabilites)}
    for langue in sorted({message.langue for message in messages}):
        paires = [(m, p) for m, p in zip(messages, probabilites) if m.langue == langue]
        rapport[langue] = mesurer(*zip(*paires))
    return rapport


def evaluer(modele, jeux):
    rapport = {}
    for nom, messages in jeux.items():
        probabilites = modele.predict_proba([message.texte for message in messages])[:, 1]
        if any(message.arnaque for message in messages):
            rapport[nom] = mesurer_par_langue(messages, probabilites)
        else:  # Aucune arnaque connue : seule la part d'alertes a un sens.
            rapport[nom] = {"messages": len(messages), "part_alertes": round(float((probabilites >= SEUIL).mean()), 3)}
    return rapport


def main():
    gabarits = generer()
    messages, jeux = list(gabarits), {"test_manuel": lire_test_manuel()}
    if donnees_externes.disponibles():
        dialogues, test_dialogues = donnees_externes.partager(donnees_externes.lire_dialogues())
        sms, test_sms = donnees_externes.partager(donnees_externes.lire_sms_arabes())
        messages += dialogues + sms
        jeux |= {"dialogues_darija": test_dialogues, "sms_arabes_ordinaires": test_sms,
                 "publicites_arabes": donnees_externes.partager(donnees_externes.lire_sms_arabes("spam"))[1]}
    else:
        print("Jeux externes absents : modèle réduit aux gabarits. Voir python telecharger.py")
    textes = [message.texte for message in messages]
    etiquettes = [message.arnaque for message in messages]

    # Un gabarit est entièrement soit appris, soit testé : sinon le modèle reconnaîtrait ses propres phrases.
    decoupage = StratifiedGroupKFold(n_splits=5, shuffle=True, random_state=GRAINE)
    croisees = cross_val_predict(creer_modele(), textes, etiquettes, groups=[str(m.gabarit) for m in messages],
                                 cv=decoupage, method="predict_proba", n_jobs=5,
                                 params={"logisticregression__sample_weight": calculer_poids(messages)})[:, 1]
    modele = entrainer(messages)

    # Mêmes données, même code et même scikit-learn : même version.
    code = [(DOSSIER / nom).read_text(encoding="utf-8") for nom in ("entrainer.py", "normalisation.py")]
    empreinte = hashlib.sha256(json.dumps([textes, etiquettes, code, sklearn.__version__]).encode()).hexdigest()[:8]
    version = f"tfidf-logreg-{empreinte}"
    evaluation = {
        "version": version,
        "avertissement": "Peu de vrais messages, aucune vraie arnaque : ces chiffres ne mesurent pas l'efficacité réelle.",
        "seuil": SEUIL,
        "entrainement": dict(Counter(message.source for message in messages)),
        "validation_croisee_sur_gabarits": mesurer_par_langue(gabarits, croisees[:len(gabarits)]),
        "tests": evaluer(modele, jeux),
        "tests_avec_gabarits_seuls": evaluer(entrainer(gabarits), jeux),
    }
    FICHIER_MODELE.parent.mkdir(exist_ok=True)
    joblib.dump({"version": version, "sklearn": sklearn.__version__, "modele": modele}, FICHIER_MODELE)
    FICHIER_EVALUATION.write_text(json.dumps(evaluation, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(evaluation, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
