"""Même principe que Normalisation.java : réduire les variantes d'écriture avant l'analyse."""
import re
import unicodedata

LETTRES_ARABES = str.maketrans({"أ": "ا", "إ": "ا", "آ": "ا", "ٱ": "ا", "ى": "ي", "ة": "ه", "ؤ": "و", "ئ": "ي",
                                "ـ": None, "’": "'"})
LIEN = re.compile(r"(?:https?://|www\.)\S+|\b(?:[a-z0-9-]+\.)+[a-z]{2,63}(?:/\S*)?\b", re.IGNORECASE)
# Un nombre isolé seulement : les chiffres de « 3afak » ou « rbe7ti » sont des lettres.
NOMBRE = re.compile(r"(?<!\w)\d+(?!\w)")


def normaliser(texte: str) -> str:
    # L'adresse exacte est remplacée : les liens fictifs ne doivent rien apprendre au modèle.
    texte = LIEN.sub(" lienweb ", texte)
    texte = unicodedata.normalize("NFKD", texte)
    texte = "".join(c for c in texte if unicodedata.category(c) not in ("Mn", "Mc", "Me", "Cf"))
    texte = texte.lower().translate(LETTRES_ARABES)
    return " ".join(NOMBRE.sub("0", texte).split())
