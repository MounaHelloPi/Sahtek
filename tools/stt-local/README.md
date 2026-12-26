# Reconnaissance vocale locale (ADR 0026)

1. `pip install faster-whisper`
2. `python tools/stt-local/serveur.py --model small`
3. Dans le backoffice, « Commande par téléphone › Reconnaissance vocale », choisir « Modèle local » (adresse par défaut `http://localhost:8765`).

Rien ne sort de l'ordinateur après le téléchargement du modèle. Pour un modèle affiné, donner son dossier (format CTranslate2) à `--model`.
**Non essayé avec un vrai modèle** par l'auteur du code : à tester d'abord, et à mesurer avec les 20 phrases de test avant d'en tirer une conclusion. Si le site est en https, le navigateur peut bloquer l'appel vers l'adresse locale : à vérifier.
