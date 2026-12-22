"""Temporary emulator smoke test. Serves local pages and drives the debug app with adb.

Results are emitted as GitHub annotations because job logs are not reachable from the
authoring sandbox. Nothing here is shipped with the app.
"""

import base64
import http.server
import io
import os
import subprocess
import sys
import threading
import time

PKG = "io.github.snowgemm.catbrowser"
ACTIVITY = f"{PKG}/.MainActivity"
PORT = 8000
BASE = f"http://10.0.2.2:{PORT}"
REQUESTS = []

FULL = "position:fixed;inset:0;display:flex;align-items:center;justify-content:center;font-size:40px"


def page(body):
    return (
        "<!doctype html><meta charset=utf-8>"
        "<meta name=viewport content='width=device-width,initial-scale=1'>"
        + body
    )


PAGES = {
    "/blank-link.html": page(
        f"<a href='/opened.html?via=target_blank' target=_blank style='{FULL};background:#fc0'>OPEN NEW TAB</a>"
        "<script>fetch('/report?loaded=blank_link')</script>"
    ),
    "/window-open.html": page(
        f"<button style='{FULL}' onclick=\"const w = window.open('/opened.html?via=window_open');"
        "fetch('/report?window_open_returned=' + (w !== null))\">OPEN WINDOW</button>"
        "<script>fetch('/report?loaded=window_open')</script>"
    ),
    "/opened.html": page(
        "<h1>Opened page</h1><script>fetch('/report?opened=' + new URLSearchParams(location.search).get('via')"
        " + '&opener=' + (window.opener !== null))</script>"
    ),
    "/first.html": page(
        f"<a href='/second.html' style='{FULL};background:#cdf'>GO TO SECOND</a>"
        "<script>fetch('/report?loaded=first')</script>"
    ),
    "/second.html": page("<h1>Second page</h1><script>fetch('/report?loaded=second')</script>"),
}


class Handler(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        REQUESTS.append(self.path)
        body = PAGES.get(self.path.split("?")[0], "").encode()
        self.send_response(200 if body or self.path.startswith("/report") else 404)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, fmt, *args):
        print("server:", fmt % args, flush=True)


def adb(*args, check=True, timeout=90):
    result = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    if check and result.returncode != 0:
        raise RuntimeError(f"adb {args}: {result.stderr.decode(errors='replace')}")
    return result.stdout.decode(errors="replace")


def wait_for(predicate, timeout):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if predicate():
            return True
        time.sleep(0.5)
    return False


def requested(fragment):
    return any(fragment in path for path in REQUESTS)


def count(prefix):
    return sum(1 for path in REQUESTS if path.startswith(prefix))


def pid():
    return adb("shell", "pidof", PKG, check=False).strip()


def screen_size():
    size = adb("shell", "wm", "size").split(":")[-1].strip()
    width, height = size.split("x")
    return int(width), int(height)


def tap_center():
    width, height = screen_size()
    adb("shell", "input", "tap", str(width // 2), str(height // 2))


def annotate(level, title, message):
    escaped = message.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    print(f"::{level} title={title}::{escaped}", flush=True)


def screenshot(name):
    try:
        from PIL import Image

        raw = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout
        image = Image.open(io.BytesIO(raw)).convert("RGB")
        image.thumbnail((300, 660))
        out = io.BytesIO()
        image.save(out, "JPEG", quality=45)
        annotate("notice", f"SCREENSHOT {name}", base64.b64encode(out.getvalue()).decode())
    except Exception as error:  # Screenshots are diagnostic only.
        print("screenshot failed", error)


def crash_lines():
    log = adb("logcat", "-d", "-v", "brief", check=False, timeout=120)
    lines = log.splitlines()
    for index, line in enumerate(lines):
        if "FATAL EXCEPTION" in line:
            return "\n".join(lines[index : index + 25])
    return ""


def fresh_launch(path, loaded_marker):
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "pm", "clear", PKG)
    adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS", check=False)
    REQUESTS.clear()
    adb("logcat", "-c")
    adb("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", f"{BASE}{path}", "-n", ACTIVITY)
    if not wait_for(lambda: requested(loaded_marker), 120):
        screenshot(f"not-loaded{path.replace('/', '-')}")
        raise RuntimeError(f"page {path} never loaded; crash={crash_lines()[:1500]}")
    time.sleep(4)


def new_window_scenario(path, marker, opened_marker):
    fresh_launch(path, marker)
    before = pid()
    tap_center()
    opened = wait_for(lambda: requested(opened_marker), 30)
    time.sleep(4)
    after = pid()
    crash = crash_lines()
    ok = opened and before and before == after and not crash
    details = f"opened={opened} pid_before={before} pid_after={after}\nrequests={REQUESTS}"
    if crash:
        details += "\n" + crash
    screenshot(opened_marker.split("=")[-1].split("&")[0])
    return ok, details


def rotation_scenario():
    """Rotating must not reload the launch link over the page the user navigated to."""
    fresh_launch("/first.html", "loaded=first")
    tap_center()
    if not wait_for(lambda: requested("loaded=second"), 30):
        return False, f"could not navigate to second page: {REQUESTS}"
    time.sleep(3)
    first_before = count("/first.html")
    adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
    adb("shell", "settings", "put", "system", "user_rotation", "1")
    time.sleep(10)
    first_after = count("/first.html")
    screenshot("after-rotation")
    adb("shell", "settings", "put", "system", "user_rotation", "0")
    time.sleep(3)
    ok = first_after == first_before and not crash_lines()
    return ok, f"launch page requests before/after rotation={first_before}/{first_after}\nrequests={REQUESTS}"


SCENARIOS = {
    "target_blank": lambda: new_window_scenario("/blank-link.html", "loaded=blank_link", "opened=target_blank"),
    "window_open": lambda: new_window_scenario("/window-open.html", "loaded=window_open", "opened=window_open"),
    "rotation": rotation_scenario,
}


def main():
    server = http.server.ThreadingHTTPServer(("0.0.0.0", PORT), Handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    names = os.environ.get("SCENARIOS", ",".join(SCENARIOS)).split(",")
    label = os.environ.get("LABEL", "")
    summary = []
    for name in names:
        try:
            ok, details = SCENARIOS[name]()
        except Exception as error:
            ok, details = False, f"harness error: {error}"
        summary.append(f"{'PASS' if ok else 'FAIL'} {name}")
        annotate("notice" if ok else "warning", f"{label} {name} {'PASS' if ok else 'FAIL'}", details[:3000])
    annotate("notice", f"{label} SUMMARY", "\n".join(summary))
    # The comparison is informative; results are read from annotations.
    return 0


if __name__ == "__main__":
    sys.exit(main())
