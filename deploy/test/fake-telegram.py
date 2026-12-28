"""Stands in for Telegram in tests and prints the text of each message.  python3 fake-telegram.py 8099"""
import json
import sys
from http.server import BaseHTTPRequestHandler, HTTPServer


class Telegram(BaseHTTPRequestHandler):
    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        if "text" in body:
            print(body["text"], flush=True)
        answer = json.dumps({"ok": True, "result": {
            "message_id": 1, "date": 0, "chat": {"id": 1, "type": "private"}}}).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(answer)))
        self.end_headers()
        self.wfile.write(answer)

    def log_message(self, *args):
        pass


HTTPServer(("", int(sys.argv[1])), Telegram).serve_forever()
