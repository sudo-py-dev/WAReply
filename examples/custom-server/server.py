#!/usr/bin/env python3
"""A small custom server for WAReply. Python 3 standard library only.

Run:   python3 server.py
Token: TOKEN=mysecret python3 server.py   (then add the header "Authorization: Bearer mysecret" in the rule)
Port:  PORT=9000 python3 server.py

WAReply sends a POST with a JSON body and expects {"reply": "..."} or {"replies": ["...", "..."]}.
This server listens on plain http, so put an https address in front of it (see README.md).
"""
import hmac
import json
import os
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

TOKEN = os.environ.get("TOKEN", "")
PORT = int(os.environ.get("PORT", "8080"))
MAX_BODY = 16 * 1024


def answer(message, sender):
    """Your logic goes here. Return a list of replies, or an empty list to let the rule's own reply run."""
    text = message.lower()
    name = sender or "there"
    if "hours" in text or "open" in text:
        return [f"Hi {name}, we are open 9 to 6, Sunday to Thursday."]
    if "price" in text:
        return ["Our prices are on our website.", "Ask here if you need a quote."]
    if "time" in text:
        return [time.strftime("It is %H:%M on this server.")]
    return []


class Handler(BaseHTTPRequestHandler):
    def _send(self, code, body=None):
        data = json.dumps(body).encode() if body is not None else b""
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_POST(self):
        if TOKEN:
            sent = self.headers.get("Authorization", "")
            if not hmac.compare_digest(sent, f"Bearer {TOKEN}"):
                return self._send(401, {"error": "unauthorized"})
        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            return self._send(400, {"error": "bad length"})
        if length <= 0 or length > MAX_BODY:
            return self._send(413, {"error": "bad size"})
        try:
            data = json.loads(self.rfile.read(length))
            message = str(data["message"])
        except (ValueError, KeyError, TypeError):
            return self._send(400, {"error": "bad json"})
        replies = answer(message, str(data.get("sender", "")))
        # Only the sender's name is logged: never the message, the number or the token.
        print(f"{time.strftime('%H:%M:%S')} from {data.get('sender') or 'unknown'}: {len(replies)} reply(ies)", flush=True)
        if not replies:
            return self._send(204)  # not 200, so WAReply uses the rule's own reply
        self._send(200, {"replies": replies})

    def log_message(self, *args):
        pass


if __name__ == "__main__":
    print(f"Listening on http://127.0.0.1:{PORT}" + (" (token required)" if TOKEN else " (no token)"))
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
