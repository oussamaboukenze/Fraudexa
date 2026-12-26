"""Télécharge les deux jeux publics (environ 6 Mo) dans donnees/externes/ : python telecharger.py"""
import hashlib
import io
import zipfile
from http.client import IncompleteRead
from urllib.request import Request, urlopen

from donnees_externes import EMPREINTES, EXTERNES

SMS = "https://zenodo.org/api/records/24934692/files/ARA_SMS_Dataset_Final.csv/content"
ARCHIVE = "https://zenodo.org/api/records/20039126/files/VISH-DARIJA-TTS-v1.0.zip/content"
TAILLE_ARCHIVE = 4_221_718_310


class FichierDistant(io.RawIOBase):
    """Lit des morceaux de l'archive de 4,2 Go (surtout de l'audio) sans la télécharger entière."""

    position = 0

    def readable(self):
        return True

    def seekable(self):
        return True

    def tell(self):
        return self.position

    def seek(self, decalage, origine=0):
        self.position = decalage + (0, self.position, TAILLE_ARCHIVE)[origine]
        return self.position

    def readinto(self, tampon):
        if self.position >= TAILLE_ARCHIVE:
            return 0
        fin = min(TAILLE_ARCHIVE, self.position + len(tampon)) - 1
        requete = Request(ARCHIVE, headers={"Range": f"bytes={self.position}-{fin}"})
        for essai in range(3):  # Zenodo coupe parfois une réponse avant la fin.
            try:
                with urlopen(requete, timeout=60) as reponse:
                    if reponse.status != 206:
                        raise SystemExit("Le serveur refuse la lecture partielle.")
                    morceau = reponse.read()
                break
            except (IncompleteRead, OSError):
                if essai == 2:
                    raise
        tampon[:len(morceau)] = morceau
        self.position += len(morceau)
        return len(morceau)


def main():
    EXTERNES.mkdir(exist_ok=True)
    archive = None
    for nom, empreinte in EMPREINTES.items():
        fichier = EXTERNES / nom
        if fichier.exists() and hashlib.sha256(fichier.read_bytes()).hexdigest() == empreinte:
            print("Déjà présent :", nom)
            continue
        if nom.endswith(".csv"):
            with urlopen(SMS, timeout=60) as reponse:
                contenu = reponse.read()
        else:
            archive = archive or zipfile.ZipFile(io.BufferedReader(FichierDistant(), 1 << 20))
            contenu = archive.read(f"data/{nom}")
        if hashlib.sha256(contenu).hexdigest() != empreinte:
            raise SystemExit(f"Fichier inattendu, non enregistré : {nom}")
        fichier.write_bytes(contenu)
        print("Téléchargé :", nom)


if __name__ == "__main__":
    main()
