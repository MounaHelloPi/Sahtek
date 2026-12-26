#!/usr/bin/env python3
"""Reconnaissance vocale LOCALE pour Sahtek (ADR 0026). Aucun service payant, aucun envoi sur Internet.

Un petit serveur sur 127.0.0.1:8765 : le backoffice lui envoie l'audio du micro, il rend le texte.
Il utilise faster-whisper (licence MIT) sur le processeur, avec un modèle quantifié en 8 bits.

    pip install faster-whisper
    python tools/stt-local/serveur.py --model small
    python tools/stt-local/serveur.py --model C:\\chemin\\vers\\mon-modele-ctranslate2   # modèle affiné à ta voix

Le premier lancement télécharge le modèle (il faut alors Internet), ensuite tout est local.
ÉTAT : écrit et relu, PAS essayé avec un vrai modèle dans l'environnement de développement (pas d'accès au
téléchargement des modèles). À essayer sur ton ordinateur avant de compter dessus.
"""
import argparse
import json
import os
import tempfile
from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.parse import parse_qs, urlparse

parser = argparse.ArgumentParser()
parser.add_argument("--model", default="small", help="tiny, base, small, medium… ou le dossier d'un modèle converti")
parser.add_argument("--port", type=int, default=8765)
parser.add_argument("--compute", default="int8", help="int8 (processeur), float16 (carte graphique)")
args = parser.parse_args()

from faster_whisper import WhisperModel  # noqa: E402  (après l'analyse des arguments : message d'aide rapide)

print("Chargement du modèle", args.model, "…", flush=True)
MODEL = WhisperModel(args.model, device="cpu", compute_type=args.compute)
print("Prêt sur http://127.0.0.1:%d (Ctrl+C pour arrêter)" % args.port, flush=True)


class Handler(BaseHTTPRequestHandler):
    def _cors(self):
        # Le backoffice (https) appelle cette adresse locale : autorisé explicitement, y compris l'accès réseau privé.
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "POST, GET, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type")
        self.send_header("Access-Control-Allow-Private-Network", "true")

    def do_OPTIONS(self):
        self.send_response(204)
        self._cors()
        self.end_headers()

    def do_GET(self):
        self.send_response(200)
        self._cors()
        self.send_header("Content-Type", "application/json")
        self.end_headers()
        self.wfile.write(json.dumps({"ok": True, "model": args.model}).encode())

    def do_POST(self):
        url = urlparse(self.path)
        if url.path != "/transcribe":
            self.send_error(404)
            return
        lang = (parse_qs(url.query).get("lang") or ["fr"])[0]
        size = int(self.headers.get("Content-Length", "0"))
        if size <= 0 or size > 25 * 1024 * 1024:
            self.send_error(400, "audio vide ou trop long")
            return
        data = self.rfile.read(size)
        with tempfile.NamedTemporaryFile(delete=False, suffix=".webm") as f:
            f.write(data)
            path = f.name
        try:
            segments, _ = MODEL.transcribe(path, language=lang, beam_size=5, vad_filter=True)
            text = " ".join(s.text.strip() for s in segments).strip()
        finally:
            os.unlink(path)
        self.send_response(200)
        self._cors()
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.end_headers()
        self.wfile.write(json.dumps({"text": text}, ensure_ascii=False).encode("utf-8"))

    def log_message(self, fmt, *a):  # pas de trace du contenu : seulement la ligne de requête
        print(self.address_string(), fmt % a, flush=True)


HTTPServer(("127.0.0.1", args.port), Handler).serve_forever()
