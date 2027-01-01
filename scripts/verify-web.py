#!/usr/bin/env python3
"""Runs the verification page of the web front-end in a real browser and reports its result (ADR-0545).

    python3 -I scripts/verify-web.py [--browser <executable>] [--build wasm|js] [--page <folder>]

The page is written by the task :verification:webPage of the Gradle build web/. The script serves it on the loopback,
opens it in a browser without a window, and waits for the result the page sends. Without --build, both the WebAssembly
and the JavaScript builds run. The page served refuses to extend the memory of WebAssembly, as the browser of a phone may:
a page has it from its start. The browser is Chrome or Chromium, or Firefox when its name says so.
Firefox needs a display for WebGL (xvfb-run) and a sound output, which may be virtual. Standard library only.
Exit code: 0 if every check passed, 1 if one failed or if the page sent nothing, 2 without page or browser.
"""

import argparse
import base64
import functools
import hashlib
import http.server
import pathlib
import queue
import shutil
import subprocess
import sys
import tempfile
import threading

ROOT = pathlib.Path(__file__).resolve().parent.parent
PAGE = ROOT / "web" / "verification" / "build" / "web"
BROWSERS = ("google-chrome", "chromium", "chromium-browser", "/opt/pw-browsers/chromium")
TIMEOUT = 60
CHROME = ("--headless=new", "--no-first-run", "--autoplay-policy=no-user-gesture-required", "--window-size=960,540",
          "--enable-unsafe-swiftshader", "--enable-logging=stderr", "--no-sandbox")
FIREFOX = """user_pref("media.autoplay.default", 0);
user_pref("media.autoplay.blocking_policy", 0);
user_pref("webgl.force-enabled", true);
user_pref("datareporting.policy.dataSubmissionEnabled", false);
"""


REFUSAL = b"""<head><script>
if (window.WebAssembly) {
    const Memory = WebAssembly.Memory;
    WebAssembly.Memory = function(limits) {
        return new Memory(Object.assign({}, limits, {maximum: limits.initial}));
    };
    WebAssembly.Memory.prototype = Memory.prototype;
}
</script>"""


class Handler(http.server.SimpleHTTPRequestHandler):
    """Gives the files of the page, takes its result, and sends back what its network checks send."""

    extensions_map = {**http.server.SimpleHTTPRequestHandler.extensions_map, ".wasm": "application/wasm"}

    def do_GET(self):
        if self.headers.get("Upgrade", "").lower() == "websocket":
            self.close_connection = True
            if self.path == "/relay":
                self.relay_messages()
            else:
                self.echo_messages()
        elif self.path.split("?")[0] == "/":
            self.send_index()
        else:
            super().do_GET()

    def send_index(self):
        """Gives the page, its memory refused to extend."""
        content = pathlib.Path(self.directory, "index.html").read_bytes().replace(b"<head>", REFUSAL, 1)
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(content)))
        self.end_headers()
        self.wfile.write(content)

    def do_POST(self):
        content = self.rfile.read(int(self.headers.get("Content-Length", 0)))
        if self.path == "/result":
            self.server.results.put(content.decode("utf-8"))
            self.send_response(204)
            self.end_headers()
        else:
            self.send_response(201)
            self.send_header("X-Kind", self.headers.get("X-Kind", ""))
            self.send_header("Content-Length", str(len(content)))
            self.end_headers()
            self.wfile.write(content)

    def accept_socket(self, protocol=""):
        """Accepts a WebSocket (RFC 6455)."""
        key = self.headers["Sec-WebSocket-Key"] + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        self.wfile.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                          "%sSec-WebSocket-Accept: %s\r\n\r\n"
                          % (protocol, base64.b64encode(hashlib.sha1(key.encode()).digest()).decode())).encode())

    def read_frame(self):
        """Reads a frame of 65,535 bytes at most; returns its kind and the same frame without its mask."""
        first, length = self.rfile.read(2)
        size = length & 127
        extended = self.rfile.read(2) if size == 126 else b""
        size = int.from_bytes(extended, "big") if extended else size
        mask = self.rfile.read(4)
        content = bytes(byte ^ mask[index % 4] for index, byte in enumerate(self.rfile.read(size)))
        return first & 15, bytes((first, length & 127)) + extended + content

    def echo_messages(self):
        """Sends the messages back until the goodbye of the page."""
        self.accept_socket("Sec-WebSocket-Protocol: echo\r\n")
        kind = 0
        while kind != 8:
            kind, frame = self.read_frame()
            self.wfile.write(frame)

    def relay_messages(self):
        """Gives the messages of each connection to the other one: the two ends of a session, in the same page."""
        self.accept_socket()
        with self.server.lock:
            first = self.server.waiting is None
            if first:
                self.server.waiting = self.wfile, queue.Queue()
            other, answer = self.server.waiting
            if not first:
                self.server.waiting = None
                answer.put(self.wfile)
        if first:
            other = answer.get(timeout=TIMEOUT)
        kind = 0
        while kind != 8:
            try:
                kind, frame = self.read_frame()
                (self.wfile if kind == 8 else other).write(frame)
            except (ValueError, OSError):
                return

    def log_message(self, *arguments):
        pass


def command(browser, profile, address):
    """The command that opens the address without a window."""
    if "firefox" in pathlib.Path(browser).name:
        (pathlib.Path(profile) / "user.js").write_text(FIREFOX, encoding="utf-8")
        return [browser, "--headless", "--no-remote", "--profile", profile, address]
    return [browser, *CHROME, "--user-data-dir=" + profile, address]


def verify(browser, server, build):
    """Runs one build of the page; returns whether every check passed."""
    server.waiting = None
    address = "http://127.0.0.1:%d/?build=%s" % (server.server_address[1], build)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as profile, tempfile.TemporaryFile("w+") as output:
        process = subprocess.Popen(command(browser, profile, address), stdout=output, stderr=subprocess.STDOUT)
        try:
            result = server.results.get(timeout=TIMEOUT)
        except queue.Empty:
            result = None
        finally:
            process.terminate()
            try:
                process.wait(10)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()
        print("== %s, %s" % (pathlib.Path(browser).name, build))
        if result is None:
            output.seek(0)
            print(output.read()[-4000:])
            print("The page sent no result in %d s" % TIMEOUT)
            return False
        print(result, end="")
        return result.splitlines()[-1].startswith("PASSED ")


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--browser")
    parser.add_argument("--build", choices=("wasm", "js"))
    parser.add_argument("--page", default=str(PAGE))
    options = parser.parse_args()
    browser = options.browser or next(filter(None, map(shutil.which, BROWSERS)), None)
    if browser is None or not pathlib.Path(options.page, "index.html").is_file():
        print("No browser found" if browser is None else "No page in %s: run :verification:webPage" % options.page)
        return 2
    handler = functools.partial(Handler, directory=options.page)
    with http.server.ThreadingHTTPServer(("127.0.0.1", 0), handler) as server:
        server.results = queue.Queue()
        server.lock = threading.Lock()
        threading.Thread(target=server.serve_forever, daemon=True).start()
        results = [verify(browser, server, build) for build in ([options.build] if options.build else ["wasm", "js"])]
        server.shutdown()
    return 0 if all(results) else 1


if __name__ == "__main__":
    sys.exit(main())
