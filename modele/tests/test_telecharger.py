"""Téléchargement testé sans réseau : un faux serveur remplace Zenodo."""
import hashlib
import io
import re
import zipfile
from http.client import IncompleteRead

import pytest

import telecharger

SMS = "ARA_SMS_Dataset_Final.csv"
DIALOGUES = "dialogues_scam_public.json"


class Reponse(io.BytesIO):
    status = 206


@pytest.fixture
def serveur(monkeypatch, tmp_path):
    archive = io.BytesIO()
    with zipfile.ZipFile(archive, "w") as fichier:
        fichier.writestr(f"data/{DIALOGUES}", "[]")
    contenu, appels = archive.getvalue(), []

    def urlopen(requete, timeout):
        appels.append(requete)
        if requete == telecharger.SMS:
            return Reponse(b"Message,Label\n")
        if len(appels) == 2:  # La première lecture de l'archive est coupée.
            raise IncompleteRead(b"")
        debut, fin = map(int, re.findall(r"\d+", requete.get_header("Range")))
        return Reponse(contenu[debut:fin + 1])

    monkeypatch.setattr(telecharger, "urlopen", urlopen)
    monkeypatch.setattr(telecharger, "EXTERNES", tmp_path / "externes")
    monkeypatch.setattr(telecharger, "TAILLE_ARCHIVE", len(contenu))
    monkeypatch.setattr(telecharger, "EMPREINTES", {
        SMS: hashlib.sha256(b"Message,Label\n").hexdigest(), DIALOGUES: hashlib.sha256(b"[]").hexdigest()})
    return appels


def test_telechargement_malgre_une_coupure_puis_rien_a_refaire(serveur):
    telecharger.main()
    assert (telecharger.EXTERNES / SMS).read_bytes() == b"Message,Label\n"
    assert (telecharger.EXTERNES / DIALOGUES).read_bytes() == b"[]"
    nombre = len(serveur)
    telecharger.main()
    assert len(serveur) == nombre


def test_fichier_modifie_refuse(serveur, monkeypatch):
    monkeypatch.setattr(telecharger, "EMPREINTES", {SMS: "0" * 64})
    with pytest.raises(SystemExit, match="inattendu"):
        telecharger.main()
    assert not (telecharger.EXTERNES / SMS).exists()


def test_serveur_sans_lecture_partielle(serveur, monkeypatch):
    monkeypatch.setattr(Reponse, "status", 200)
    monkeypatch.setattr(telecharger, "EMPREINTES", {DIALOGUES: "0" * 64})
    serveur.extend(["", ""])
    with pytest.raises(SystemExit, match="lecture partielle"):
        telecharger.main()
