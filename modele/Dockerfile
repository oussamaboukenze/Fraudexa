# Étape 1 : dépendances, données publiques (empreintes vérifiées) et entraînement.
FROM python:3.12-slim AS entrainement
WORKDIR /app
RUN python -m venv /venv
ENV PATH=/venv/bin:$PATH
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY telecharger.py donnees_externes.py donnees.py normalisation.py ./
COPY donnees/ donnees/
RUN python telecharger.py
COPY entrainer.py .
RUN python entrainer.py
# pip et les tests des bibliothèques ne servent plus : image plus légère.
RUN pip uninstall -q -y pip && find /venv -type d -name tests -prune -exec rm -rf {} +

# Étape 2 : seulement ce qu'il faut pour répondre, sans les données.
FROM python:3.12-slim
WORKDIR /app
RUN useradd --uid 10001 --no-create-home --shell /usr/sbin/nologin fraudexa
COPY --from=entrainement /venv /venv
COPY service.py entrainer.py donnees.py donnees_externes.py normalisation.py ./
COPY --from=entrainement /app/artefacts/ artefacts/
ENV PATH=/venv/bin:$PATH PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 MODELE_HOTE=0.0.0.0 MODELE_PORT=8000
USER 10001
EXPOSE 8000
CMD ["python", "service.py"]
