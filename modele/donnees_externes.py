"""Lit deux jeux publics (CC BY 4.0) placés dans donnees/externes/. Voir donnees/SOURCES.md."""
import csv
import hashlib
import json
import re

from donnees import DOSSIER, Message
from normalisation import normaliser

EXTERNES = DOSSIER / "externes"
FICHIERS = ("ARA_SMS_Dataset_Final.csv", "dialogues_normal_public.json", "dialogues_scam_public.json")
# Empreintes des fichiers utilisés : un fichier modifié donnerait un autre modèle.
EMPREINTES = {
    "ARA_SMS_Dataset_Final.csv": "32cf9ca6f209c8c73e203424b3c51c91b785827af639c2a8f0537c5026b591d0",
    "dialogues_normal_public.json": "97070754897a7cf48af37a34cbfbe1d943e690194a0d23a8296ae17c040d4d82",
    "dialogues_scam_public.json": "1491a212151bea5fb667204a1c2bc75e32e2a7d112b374da9ec178ced008e19c",
}
SMS_ARABES = 1500  # Assez pour varier les messages ordinaires sans noyer les autres.


def disponibles():
    return all((EXTERNES / nom).exists() for nom in FICHIERS)


def partager(messages):
    """Sépare ce qui sert à apprendre de ce qui est réservé au test."""
    return ([m for m in messages if not reserve_au_test(m.gabarit)], [m for m in messages if reserve_au_test(m.gabarit)])


def reserve_au_test(cle):
    """Environ 30 % des groupes, toujours les mêmes, ne servent jamais à l'entraînement."""
    return int(hashlib.sha256(cle.encode()).hexdigest(), 16) % 10 < 3


def nettoyer(texte):
    # Traces de fabrication présentes presque d'un seul côté : le modèle les apprendrait à la place de l'arnaque.
    texte = re.sub(r"\[[A-Z_]*(?:AMOUNT|CODE|NUMBER|OTP|PIN)[A-Z_]*\]", "100", texte)
    texte = re.sub(r"\[[A-Z_]+\]", " ", texte)
    texte = re.sub(r"(?<=\w)-(?=\w)", "", texte)
    return re.sub(r"\s+", " ", re.sub(r"[^\w\s:/.']", " ", texte)).strip()


def lire_dialogues():
    """Ce que dit l'appelant, regroupé en un message, dans les deux écritures de la darija."""
    messages, vus = [], set()
    for arnaque, nom in enumerate(FICHIERS[1:]):
        for dialogue in json.loads((EXTERNES / nom).read_text(encoding="utf-8")):
            tours = [tour for tour in dialogue["dialogue"] if tour["s"] == "Speaker 1"]
            groupe = f"dialogue:{arnaque}:{dialogue['theme'].strip().lower()}"
            for langue, champ in (("darija_latin", "t"), ("darija_arabe", "t_ar")):
                texte = nettoyer(" ".join(tour.get(champ) or "" for tour in tours))[:1000]
                if texte and texte not in vus:  # Des centaines de dialogues sont en double.
                    vus.add(texte)
                    messages.append(Message(texte, arnaque, langue, groupe, "dialogues"))
    return messages


def lire_sms_arabes(etiquette="ham"):
    """« ham » : messages ordinaires. « spam » : surtout de la publicité, donc jamais étiqueté arnaque."""
    with (EXTERNES / FICHIERS[0]).open(encoding="utf-8-sig", newline="") as fichier:
        textes = {normaliser(ligne["Message"]): ligne["Message"].strip()
                  for ligne in csv.DictReader(fichier) if ligne["Label"] == etiquette}
    choisis = sorted((cle for cle in textes if len(cle) >= 15), key=lambda cle: hashlib.sha256(cle.encode()).digest())
    return [Message(textes[cle][:1000], 0, "arabe", f"sms:{cle}", "sms") for cle in choisis[:SMS_ARABES]]
