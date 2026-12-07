#!/usr/bin/env python3
"""ci_hosting_server.py — Local CI-only HTTP server for Firebase Hosting verification.

Serves firebase/hosting-prod/ on 127.0.0.1:4173 for OWASP ZAP DAST E2E testing.
Never bound to 0.0.0.0 — strictly loopback-only for CI use.

Reads security headers from firebase.json hosting.headers and applies them to every
response so ZAP tests the real configured security posture.

WARNING: For CI/CD use only. Do not use for production serving.
"""

import argparse
import http.server
import json
import os
import signal
import sys
from pathlib import Path


ROOT = Path(__file__).resolve().parent.parent
HOSTING_PROD = ROOT / "firebase" / "hosting-prod"
FIREBASE_JSON = ROOT / "firebase.json"


def load_headers():
    """Load hosting.headers from firebase.json. Return list of (key, value) tuples."""
    try:
        with open(FIREBASE_JSON, "r", encoding="utf-8") as f:
            config = json.load(f)
    except FileNotFoundError:
        print(f"[ci_hosting_server] WARNING: {FIREBASE_JSON} not found; serving without custom headers", file=sys.stderr)
        return []
    hosting = config.get("hosting", {})
    headers = hosting.get("headers", [])
    result = []
    for entry in headers:
        source = entry.get("source", "")
        for h in entry.get("headers", []):
            key = h.get("key", "")
            value = h.get("value", "")
            if key and value:
                result.append((key, value))
    return result


class Handler(http.server.SimpleHTTPRequestHandler):
    """Request handler that serves firebase/hosting-prod/ with configured headers."""

    def __init__(self, *args, **kwargs):
        self._headers = load_headers()
        super().__init__(*args, directory=str(HOSTING_PROD), **kwargs)

    def send_head(self):
        """Override to inject configured security headers on every response."""
        # Call parent to resolve path and check existence
        path = self.translate_path(self.path)
        if not os.path.exists(path) or os.path.isdir(path):
            # Serve 404.html for missing paths or directories (Firebase Hosting behavior)
            self.path = "/404.html"
        return super().send_head()

    def end_headers(self):
        """Inject configured security headers before sending response headers."""
        for key, value in self._headers:
            self.send_header(key, value)
        super().end_headers()


def main():
    parser = argparse.ArgumentParser(description="Local CI-only HTTP server for firebase/hosting-prod/")
    parser.add_argument("--port", type=int, default=4173, help="Port to listen on (default: 4173)")
    parser.add_argument("--dir", type=str, default=str(HOSTING_PROD), help="Directory to serve (default: firebase/hosting-prod)")
    parser.add_argument("--bind", type=str, default="127.0.0.1", help="Bind address (default: 127.0.0.1, loopback only)")
    args = parser.parse_args()

    if args.bind != "127.0.0.1":
        print(f"[ci_hosting_server] ERROR: binding to {args.bind} is unsafe; use 127.0.0.1 only", file=sys.stderr)
        sys.exit(1)

    if not HOSTING_PROD.exists():
        print(f"[ci_hosting_server] ERROR: {HOSTING_PROD} does not exist", file=sys.stderr)
        sys.exit(1)

    # Prevent directory listing: missing index.html -> serve 404.html
    # (send_head handles this via path rewrite to /404.html)

    server = http.server.ThreadingHTTPServer((args.bind, args.port), Handler)
    print(f"[ci_hosting_server] Serving {HOSTING_PROD} on http://{args.bind}:{args.port}")
    print(f"[ci_hosting_server] Press Ctrl+C to stop")

    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print(f"\n[ci_hosting_server] Shutting down...")
        server.shutdown()
        server.server_close()
        print(f"[ci_hosting_server] Stopped")


if __name__ == "__main__":
    main()
