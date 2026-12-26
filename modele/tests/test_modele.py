import json
import logging

import pytest
from fastapi.testclient import TestClient

import donnees_externes
import service
from donnees import Message, generer, lire_gabarits, lire_test_manuel
from entrainer import FICHIER_EVALUATION, calculer_poids, creer_modele, mesurer
from normalisation import normaliser

client = TestClient(service.app)


def probabilite(message):
    reponse = client.post("/predictions", json={"message": message})
    assert reponse.status_code == 200
    return reponse.json()["probabilite"]


@pytest.mark.parametrize("brut, attendu", [
    ("  RÉGLEZ   Immédiatement ", "reglez immediatement"),
    ("أرسِـل الرمزَ إلى", "ارسل الرمز الي"),
    ("3afak rbe7ti 1500 dh", "3afak rbe7ti 0 dh"),
    ("Voir http://a.example/x?y=1 ou www.b.example", "voir lienweb ou lienweb"),
    ("co\u200bde", "code"),
])
def test_normalisation(brut, attendu):
    assert normaliser(brut) == attendu


def test_donnees_reproductibles_equilibrees_et_sans_champ_oublie():
    messages = generer()
    assert messages == generer()
    assert not [m for m in messages if "{" in m.texte or "}" in m.texte]
    for langue in ("francais", "arabe", "darija_arabe", "darija_latin"):
        classes = [arnaque for l, arnaque, _ in lire_gabarits() if l == langue]
        assert classes.count(0) == classes.count(1) == 16
        assert sum(m.arnaque for m in lire_test_manuel() if m.langue == langue) == 10


def test_le_jeu_manuel_est_absent_de_l_entrainement():
    appris = {normaliser(m.texte) for m in generer()}
    assert not [m.texte for m in lire_test_manuel() if normaliser(m.texte) in appris]


def test_nettoyage_des_traces_de_fabrication():
    texte = donnees_externes.nettoyer("Sift [PAYMENT_AMOUNT] l [PERSON_NAME], f had l-we9t... daba!")
    assert texte == "Sift 100 l f had lwe9t... daba"


def test_partage_stable_sans_groupe_commun():
    messages = [Message(f"texte {n}", 0, "arabe", f"groupe:{n // 2}", "sms") for n in range(400)]
    apprentissage, test = donnees_externes.partager(messages)
    assert (apprentissage, test) == donnees_externes.partager(messages)
    assert len(apprentissage) + len(test) == 400 and 60 < len(test) < 180
    assert not {m.gabarit for m in apprentissage} & {m.gabarit for m in test}


def test_poids_equilibres_entre_sources():
    messages = [Message("a", 1, "arabe", 1)] * 3 + [Message("b", 0, "arabe", 2)] \
        + [Message(str(n), n % 2, "darija_latin", f"d{n}", "dialogues") for n in range(10)]
    poids = calculer_poids(messages)
    assert sum(poids[:3]) == pytest.approx(poids[3]) == pytest.approx(sum(poids[4:]) / 2)


@pytest.mark.skipif(not donnees_externes.disponibles(), reason="python telecharger.py n'a pas été lancé")
def test_jeux_externes():
    dialogues, sms = donnees_externes.lire_dialogues(), donnees_externes.lire_sms_arabes()
    assert not [m for m in dialogues + sms if "[" in m.texte or not 0 < len(m.texte) <= 1000]
    assert {m.arnaque for m in dialogues} == {0, 1} and {m.arnaque for m in sms} == {0}
    appris = {normaliser(m.texte) for m in dialogues + sms}
    assert not [m for m in lire_test_manuel() if normaliser(m.texte) in appris]


def test_mesures():
    messages = [m for m in lire_test_manuel() if m.arnaque][:2] + [m for m in lire_test_manuel() if not m.arnaque][:2]
    mesures = mesurer(messages, [0.9, 0.1, 0.8, 0.2])
    assert mesures == {"messages": 4, "exactitude": 0.5, "precision": 0.5, "rappel": 0.5,
                       "fausses_alertes": 1, "arnaques_manquees": 1}


def test_l_evaluation_publiee_correspond_au_modele_servi():
    assert json.loads(FICHIER_EVALUATION.read_text(encoding="utf-8"))["version"] == client.get("/sante").json()["version"]


def test_entrainement_deterministe():
    messages = generer()
    textes, classes = [m.texte for m in messages], [m.arnaque for m in messages]
    exemples = [m.texte for m in lire_test_manuel()]
    un, deux = (creer_modele().fit(textes, classes).predict_proba(exemples) for _ in range(2))
    assert (un == deux).all()


def test_messages_typiques():
    assert probabilite("Donnez-moi le code reçu par SMS pour annuler le paiement") > 0.5
    assert probabilite("Votre code est 123456, ne le partagez pas") < 0.5


@pytest.mark.parametrize("corps", ["", "{", "null", "{}", '{"message":""}', '{"message":42}',
                                   '{"message":"CANARI_MODELE","inconnu":1}',
                                   '{"message":"' + "CANARI_MODELE" * 100 + '"}'])
def test_entree_invalide_refusee_sans_recopie(corps):
    reponse = client.post("/predictions", content=corps, headers={"Content-Type": "application/json"})
    assert reponse.status_code == 400
    assert reponse.json() == {"detail": "Requête invalide."}


def test_panne_interne_sans_fuite_du_message(monkeypatch, caplog):
    class ModeleEnPanne:
        def predict_proba(self, textes):
            raise ValueError(textes[0])

    monkeypatch.setitem(service.ARTEFACT, "modele", ModeleEnPanne())
    with caplog.at_level(logging.DEBUG):
        reponse = client.post("/predictions", json={"message": "CANARI_MODELE"})
    assert reponse.status_code == 500
    assert "CANARI_MODELE" not in reponse.text + caplog.text
    assert "ValueError" in caplog.text


def test_aucune_route_superflue():
    assert client.get("/docs").status_code == client.get("/openapi.json").status_code == 404
