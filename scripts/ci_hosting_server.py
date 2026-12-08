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
import sys
from pathlib import Path


ROOT = Path(__file__).resolve().parent.parent
HOSTING_PROD = ROOT / "firebase" / "hosting-prod"
FIREBASE_JSON = ROOT / "firebase.json"

# Resolved serve directory (set from --dir in main(); defaults to hosting-prod).
SERVE_DIR = HOSTING_PROD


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
        self._serve_404 = False
        super().__init__(*args, directory=str(SERVE_DIR), **kwargs)

    def version_string(self):
        """Omit interpreter/version details from the Server header (ZAP 10036)."""
        return "WCI-CI"

    def send_response(self, code, message=None):
        """Keep the 404.html body but report the real 404 status (Firebase behavior)."""
        if self._serve_404 and code == 200:
            code = 404
        super().send_response(code, message)

    def send_head(self):
        """Serve 404.html with a 404 status for missing paths or index-less directories."""
        self._serve_404 = False  # never leak the 404 status into a later request
        path = self.translate_path(self.path)
        if os.path.isdir(path):
            has_index = any(
                os.path.exists(os.path.join(path, name)) for name in ("index.html", "index.htm")
            )
            if not has_index:
                self._serve_404 = True
                self.path = "/404.html"
        elif not os.path.exists(path):
            self._serve_404 = True
            self.path = "/404.html"
        return super().send_head()

    def end_headers(self):
        """Inject configured security headers before sending response headers."""
        for key, value in self._headers:
            self.send_header(key, value)
        super().end_headers()

    def _method_not_allowed(self):
        """405 with the RFC 9110 required Allow header (and the configured headers)."""
        self.send_response(405, "Method Not Allowed")
        self.send_header("Allow", "GET, HEAD")
        self.send_header("Content-Length", "0")
        self.end_headers()

    def do_PUT(self):
        self._method_not_allowed()

    def do_DELETE(self):
        self._method_not_allowed()

    def do_POST(self):
        self._method_not_allowed()


def main():
    parser = argparse.ArgumentParser(description="Local CI-only HTTP server for firebase/hosting-prod/")
    parser.add_argument("--port", type=int, default=4173, help="Port to listen on (default: 4173)")
    parser.add_argument("--dir", type=str, default=str(HOSTING_PROD), help="Directory to serve (default: firebase/hosting-prod)")
    parser.add_argument("--bind", type=str, default="127.0.0.1", help="Bind address (default: 127.0.0.1, loopback only)")
    args = parser.parse_args()

    if args.bind != "127.0.0.1":
        print(f"[ci_hosting_server] ERROR: binding to {args.bind} is unsafe; use 127.0.0.1 only", file=sys.stderr)
        sys.exit(1)

    global SERVE_DIR
    SERVE_DIR = Path(args.dir).resolve()
    if not SERVE_DIR.exists():
        print(f"[ci_hosting_server] ERROR: {SERVE_DIR} does not exist", file=sys.stderr)
        sys.exit(1)

    server = http.server.ThreadingHTTPServer((args.bind, args.port), Handler)
    print(f"[ci_hosting_server] Serving {SERVE_DIR} on http://{args.bind}:{args.port}")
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
