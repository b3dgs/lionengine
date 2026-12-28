#!/usr/bin/env python3
"""Runs the verification page of the web front-end in a real browser and reports its result (ADR-0545).

    python3 -I scripts/verify-web.py [--browser <executable>] [--build wasm|js] [--page <folder>]

The page is written by the task :verification:webPage of the Gradle build web/. The script serves it on the loopback,
opens it in a browser without a window, and waits for the result the page sends. Without --build, both the WebAssembly
and the JavaScript builds run. The browser is Chrome or Chromium, or Firefox when its name says so.
Firefox needs a display for WebGL (xvfb-run) and a sound output, which may be virtual. Standard library only.
Exit code: 0 if every check passed, 1 if one failed or if the page sent nothing, 2 without page or browser.
"""

import argparse
import functools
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


class Handler(http.server.SimpleHTTPRequestHandler):
    """Gives the files of the page, and takes its result."""

    extensions_map = {**http.server.SimpleHTTPRequestHandler.extensions_map, ".wasm": "application/wasm"}

    def do_POST(self):
        length = int(self.headers.get("Content-Length", 0))
        self.server.results.put(self.rfile.read(length).decode("utf-8"))
        self.send_response(204)
        self.end_headers()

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
        threading.Thread(target=server.serve_forever, daemon=True).start()
        results = [verify(browser, server, build) for build in ([options.build] if options.build else ["wasm", "js"])]
        server.shutdown()
    return 0 if all(results) else 1


if __name__ == "__main__":
    sys.exit(main())
