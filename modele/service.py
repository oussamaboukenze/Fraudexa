"""Service local de prédiction : python service.py"""
import logging
import os
from typing import Annotated

import joblib
import sklearn
import uvicorn
from fastapi import FastAPI, HTTPException, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel, ConfigDict, StrictStr, StringConstraints

from entrainer import FICHIER_MODELE

JOURNAL = logging.getLogger("uvicorn.error")


def charger():
    if not FICHIER_MODELE.exists():
        raise SystemExit("Modèle absent : lancez d'abord python entrainer.py")
    # joblib peut exécuter du code : ne charger que le fichier produit ici par entrainer.py.
    artefact = joblib.load(FICHIER_MODELE)
    if artefact["sklearn"] != sklearn.__version__:
        raise SystemExit("Modèle créé avec une autre version de scikit-learn : relancez python entrainer.py")
    return artefact


ARTEFACT = charger()
app = FastAPI(title="Fraudexa - modèle", docs_url=None, redoc_url=None, openapi_url=None)


class Demande(BaseModel):
    model_config = ConfigDict(extra="forbid")
    message: Annotated[StrictStr, StringConstraints(min_length=1, max_length=1000)]


@app.exception_handler(RequestValidationError)
async def refuser(requete: Request, erreur: RequestValidationError):
    # La réponse par défaut de FastAPI recopie la valeur refusée, donc le message.
    return JSONResponse({"detail": "Requête invalide."}, status_code=400)


@app.get("/sante")
def sante():
    return {"status": "UP", "version": ARTEFACT["version"]}


@app.post("/predictions")
def predire(demande: Demande):
    try:
        probabilite = float(ARTEFACT["modele"].predict_proba([demande.message])[0, 1])
    except Exception as erreur:
        # Le type suffit : le texte de l'erreur pourrait contenir le message.
        JOURNAL.error("Prédiction impossible : %s", type(erreur).__name__)
        raise HTTPException(500, "Prédiction impossible.") from None
    return {"probabilite": round(probabilite, 4), "version": ARTEFACT["version"]}


if __name__ == "__main__":
    # Hors conteneur, rester sur 127.0.0.1 : ce service n'a pas d'authentification.
    uvicorn.run(app, host=os.environ.get("MODELE_HOTE", "127.0.0.1"),
                port=int(os.environ.get("MODELE_PORT", "8000")), access_log=False)
