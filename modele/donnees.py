"""Construit les messages synthétiques et lit le jeu de test écrit à la main."""
import csv
import random
import re
from dataclasses import dataclass
from pathlib import Path

DOSSIER = Path(__file__).parent / "donnees"
VARIANTES = 12  # Nombre de messages tirés par gabarit.
GRAINE = 2026  # Même graine : mêmes données, donc même modèle.

COMMUN = {
    "lien": ["http://suivi-dossier.example", "https://espace-client.example/r7", "www.infos-service.example",
             "http://portail-1.example/ref=88"],
    "montant": ["20", "49", "95", "120", "250", "480", "700", "1500", "3000"],
    "code": ["123456", "804417", "5521", "990312"],
    "tel": ["06 00 00 00 00", "0700000000"],
}
FRANCAIS = {
    "vite": ["immédiatement", "aujourd'hui", "dans les 24 heures", "tout de suite", "ce soir au plus tard"],
    "jour": ["demain", "lundi", "jeudi", "samedi", "le 12"],
    "service": ["La banque", "La poste", "Votre opérateur", "Le service client"],
    "nom": ["Sara", "Karim", "Nadia", "Youssef"],
    "lot": ["téléphone", "voyage", "bon d'achat", "ordinateur"],
}
ARABE = {
    "vite": ["فورا", "اليوم", "الآن", "خلال 24 ساعة"],
    "jour": ["غدا", "يوم الاثنين", "يوم الخميس", "يوم السبت"],
    "service": ["البنك", "البريد", "شركة الاتصالات", "خدمة الزبناء"],
    "nom": ["سارة", "كريم", "نادية", "يوسف"],
    "lot": ["هاتفا", "رحلة", "قسيمة شراء", "حاسوبا"],
}
DARIJA_ARABE = {
    "vite": ["دابا", "اليوم", "بالزربة", "ف هاد الساعة"],
    "jour": ["غدا", "نهار الاثنين", "نهار الخميس", "نهار السبت"],
    "service": ["البنك", "البوسطة", "سيرفيس كليان", "الشركة ديال التليفون"],
    "nom": ["سارة", "كريم", "نادية", "يوسف"],
    "lot": ["تليفون", "سفر", "بون ديال الشرا", "بيسي"],
}
DARIJA_LATIN = {
    "vite": ["daba", "lyoum", "b zerba", "f had sa3a", "dghya"],
    "jour": ["ghedda", "nhar tnin", "nhar lkhmis", "nhar sebt"],
    "service": ["lbanka", "lposta", "service client", "charika dyal tilifoun"],
    "nom": ["Sara", "Karim", "Nadia", "Youssef"],
    "lot": ["tilifoun", "voyage", "bon d'achat", "pc"],
    "khless": ["khless", "khles", "khelles", "khalles"],
    "sift": ["sift", "sayfet", "sift", "seft"],
}
VALEURS = {"francais": FRANCAIS, "arabe": ARABE, "darija_arabe": DARIJA_ARABE, "darija_latin": DARIJA_LATIN}


@dataclass(frozen=True)
class Message:
    texte: str
    arnaque: int
    langue: str
    gabarit: int | str  # Sert à ne jamais séparer les variantes d'un même gabarit entre entraînement et test.
    source: str = "gabarits"


def lire_gabarits():
    langue, arnaque = None, None
    for ligne in (DOSSIER / "gabarits.txt").read_text(encoding="utf-8").splitlines():
        ligne = ligne.strip()
        if not ligne or ligne.startswith("#"):
            continue
        titre = re.fullmatch(r"\[(\w+) (arnaque|legitime)\]", ligne)
        if titre:
            langue, arnaque = titre[1], int(titre[2] == "arnaque")
        else:
            yield langue, arnaque, ligne


def generer():
    """Crée des variantes de chaque gabarit, sans doublon, toujours dans le même ordre."""
    tirage = random.Random(GRAINE)
    messages = []
    for numero, (langue, arnaque, gabarit) in enumerate(lire_gabarits()):
        choix = COMMUN | VALEURS[langue]
        textes = set()
        for _ in range(VARIANTES):
            textes.add(re.sub(r"\{(\w+)\}", lambda champ: tirage.choice(choix[champ[1]]), gabarit))
        messages += [Message(texte, arnaque, langue, numero) for texte in sorted(textes)]
    return messages


def lire_test_manuel():
    with (DOSSIER / "test_manuel.csv").open(encoding="utf-8", newline="") as fichier:
        return [Message(ligne["texte"], int(ligne["arnaque"]), ligne["langue"], -1)
                for ligne in csv.DictReader(fichier)]
