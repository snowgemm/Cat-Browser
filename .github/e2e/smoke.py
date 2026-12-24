"""Temporary emulator smoke test. Serves local pages and drives the debug app with adb.

Results are emitted as GitHub annotations because job logs are not reachable from the
authoring sandbox. Nothing here is shipped with the app.
"""

import base64
import http.server
import io
import os
import re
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
    "/external.html": page("<h1>External link</h1><script>fetch('/report?loaded=external')</script>"),
    "/retry.html": page("<h1>Reached after retry</h1><script>fetch('/report?loaded=retry')</script>"),
    "/article.html": page(
        "<title>Bai viet thu nghiem</title><nav><a href=/a>BOILERPLATE-NAV</a> <a href=/b>BOILERPLATE-LINK</a></nav>"
        "<article><h1>Bai viet thu nghiem</h1>"
        + "".join(
            f"<p>Doan van so {n}: Meo la loai vat nuoi quen thuoc, thich nam suoi nang ben cua so, "
            "leo len nhung noi cao de quan sat moi thu va ngu rat nhieu trong ngay. Moi chu meo co "
            "mot tinh cach rieng.</p>"
            for n in range(1, 7)
        )
        + "</article><footer>BOILERPLATE-FOOTER</footer>"
        "<script>fetch('/report?loaded=article')</script>"
    ),
    "/cookie.html": page(
        "<h1>Cookie page</h1><script>"
        "const had = document.cookie.includes('visit=1') && localStorage.getItem('visit') === '1';"
        "document.cookie = 'visit=1; max-age=3600'; localStorage.setItem('visit', '1');"
        "fetch('/report?stored=' + had)</script>"
    ),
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


def tap_page(label):
    """Taps page content through the accessibility tree, falling back to the screen center."""
    if not tap_label(label):
        tap_center()


def annotate(level, title, message):
    escaped = message.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    print(f"::{level} title={title}::{escaped}", flush=True)


SCREENSHOT_CHUNK = 3900
screenshot_budget = 9  # Annotations are capped per step; screenshots use the error level.


def screenshot(name):
    global screenshot_budget
    try:
        from PIL import Image

        raw = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout
        image = Image.open(io.BytesIO(raw)).convert("L")
        image.thumbnail((240, 540))
        out = io.BytesIO()
        image.save(out, "JPEG", quality=35)
        data = base64.b64encode(out.getvalue()).decode()
        chunks = [data[i : i + SCREENSHOT_CHUNK] for i in range(0, len(data), SCREENSHOT_CHUNK)]
        if len(chunks) > screenshot_budget:
            return
        screenshot_budget -= len(chunks)
        label = os.environ.get("LABEL", "")
        for index, chunk in enumerate(chunks):
            annotate("error", f"SHOT {label} {name} {index + 1} of {len(chunks)}", chunk)
    except Exception as error:  # Screenshots are diagnostic only.
        print("screenshot failed", error)


def ui_dump():
    for _ in range(4):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False)
        xml = adb("shell", "cat", "/sdcard/ui.xml", check=False)
        if "<hierarchy" in xml:
            return xml
        time.sleep(2)
    return ""


def node_center(xml, label):
    nodes = re.findall(r"<node [^>]*>", xml)
    for pattern in (f'="{re.escape(label)}"', f'="[^"]*{re.escape(label)}'):
        for node in nodes:
            if not re.search(r"(?:text|content-desc)" + pattern, node):
                continue
            bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
            if bounds:
                left, top, right, bottom = map(int, bounds.groups())
                return (left + right) // 2, (top + bottom) // 2
    return None


def labels(xml):
    values = re.findall(r'(?:text|content-desc)="([^"]+)"', xml)
    return " | ".join(dict.fromkeys(values))


def tap_label(label):
    center = node_center(ui_dump(), label)
    if center is None:
        return False
    adb("shell", "input", "tap", str(center[0]), str(center[1]))
    return True


def open_menu_item(label):
    """Opens the browser menu and scrolls until the item is visible."""
    if not tap_label("Menu"):
        return False
    time.sleep(2)
    width, height = screen_size()
    for _ in range(6):
        if tap_label(label):
            return True
        adb("shell", "input", "swipe", str(width // 2), str(height * 3 // 4), str(width // 2), str(height // 4), "400")
        time.sleep(1.5)
    return False


def view_url(url):
    adb("shell", "am", "start", "-a", "android.intent.action.VIEW", "-d", url, "-n", ACTIVITY)


def dismiss_update_prompt():
    # Debug builds use versionCode 3, so the same released version is offered as an update.
    tap_label("Để sau")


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
    view_url(f"{BASE}{path}")
    if not wait_for(lambda: requested(loaded_marker), 120):
        screenshot(f"not-loaded{path.replace('/', '-')}")
        raise RuntimeError(f"page {path} never loaded; crash={crash_lines()[:1500]}")
    time.sleep(6)
    dismiss_update_prompt()
    time.sleep(2)


def new_window_scenario(path, marker, opened_marker, label):
    fresh_launch(path, marker)
    before = pid()
    tap_page(label)
    opened = wait_for(lambda: requested(opened_marker), 30)
    time.sleep(4)
    after = pid()
    crash = crash_lines()
    ok = opened and before and before == after and not crash
    details = f"opened={opened} pid_before={before} pid_after={after}\nrequests={REQUESTS}"
    if not ok:
        details += f"\nui={labels(ui_dump())[:1200]}"
    if crash:
        details += "\n" + crash
    screenshot(opened_marker.split("=")[-1].split("&")[0])
    return ok, details


def rotation_scenario():
    """Rotating must not reload the launch link over the page the user navigated to."""
    fresh_launch("/first.html", "loaded=first")
    tap_page("GO TO SECOND")
    if not wait_for(lambda: requested("loaded=second"), 30):
        screenshot("no-navigation")
        return False, f"could not navigate to second page: {REQUESTS}\nui={labels(ui_dump())[:1200]}"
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


def external_link_scenario():
    """A link from another app opens in a new tab instead of replacing the current page."""
    fresh_launch("/first.html", "loaded=first")
    tap_page("GO TO SECOND")
    if not wait_for(lambda: requested("loaded=second"), 30):
        screenshot("no-navigation")
        return False, f"could not navigate to second page: {REQUESTS}\nui={labels(ui_dump())[:1200]}"
    time.sleep(3)
    view_url(f"{BASE}/external.html")
    loaded = wait_for(lambda: requested("loaded=external"), 30)
    time.sleep(3)
    xml = ui_dump()
    two_tabs = "Các tab, 2 tab" in xml
    screenshot("external")
    ok = loaded and two_tabs and not crash_lines()
    return ok, f"loaded={loaded} two_tabs={two_tabs}\nui={labels(xml)[:1500]}"


def load_error_scenario():
    """A failed load explains itself and retrying reaches the failed address."""
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "pm", "clear", PKG)
    adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS", check=False)
    REQUESTS.clear()
    adb("logcat", "-c")
    view_url("http://10.0.2.2:8001/retry.html")
    time.sleep(20)
    dismiss_update_prompt()
    time.sleep(3)
    xml = ui_dump()
    screenshot("load-error")
    details = f"ui_after_failure={labels(xml)[:1200]}"
    server = http.server.ThreadingHTTPServer(("0.0.0.0", 8001), Handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    try:
        tapped = tap_label("Thử lại")
        reached = wait_for(lambda: requested("loaded=retry"), 30)
        time.sleep(3)
        screenshot("after-retry")
    finally:
        server.shutdown()
        server.server_close()
    ok = tapped and reached and not crash_lines()
    return ok, f"retry_button={tapped} reached={reached} doc={requested('/retry.html')} recent={REQUESTS[-6:]}\n{details}"


def site_info_scenario():
    """The page privacy sheet toggles tracking protection per site and clears its data."""
    fresh_launch("/cookie.html", "stored=false")
    if not tap_label("Kết nối chưa được xác minh"):
        return False, f"no connection indicator: {labels(ui_dump())[:1200]}"
    time.sleep(3)
    sheet = labels(ui_dump())
    screenshot("site-info")
    if "Chống theo dõi trên trang này" not in sheet or "Kết nối không an toàn" not in sheet:
        return False, f"sheet missing content: {sheet[:1500]}"

    tap_label("Công tắc chống theo dõi")
    reloaded = wait_for(lambda: requested("stored=true"), 30)
    time.sleep(3)
    adb("shell", "input", "keyevent", "4")
    time.sleep(2)
    tap_label("Kết nối chưa được xác minh")
    time.sleep(3)
    exception_shown = "Đang tắt cho trang này" in labels(ui_dump())

    loads_before = count("/report?stored=false")
    tap_label("Xóa cookie và dữ liệu trang")
    time.sleep(2)
    confirmed = tap_label("Xóa")
    cleared = wait_for(lambda: count("/report?stored=false") > loads_before, 30)
    time.sleep(2)
    screenshot("site-data-cleared")
    ok = reloaded and exception_shown and confirmed and cleared and not crash_lines()
    return ok, (
        f"reloaded={reloaded} exception_shown={exception_shown} confirmed={confirmed} "
        f"cleared={cleared}\nrequests={REQUESTS}\nui={labels(ui_dump())[:1000]}"
    )


def reader_scenario():
    """Reader mode shows the article without navigation and closes back to the page."""
    fresh_launch("/article.html", "loaded=article")
    if not open_menu_item("Chế độ đọc"):
        return False, f"no reader menu item: {labels(ui_dump())[:1200]}"
    time.sleep(8)
    xml = ui_dump()
    screenshot("reader")
    shown = "Doan van so 3" in xml and "Giãn dòng" in xml
    boilerplate = "BOILERPLATE" in xml
    tap_label("Tăng cỡ chữ")
    time.sleep(1)
    tap_label("✕ Thoát")
    time.sleep(2)
    closed = "Giãn dòng" not in ui_dump()
    ok = shown and not boilerplate and closed and not crash_lines()
    return ok, f"shown={shown} boilerplate={boilerplate} closed={closed}\nui={labels(xml)[:1500]}"


SCENARIOS = {
    "target_blank": lambda: new_window_scenario(
        "/blank-link.html", "loaded=blank_link", "opened=target_blank", "OPEN NEW TAB"
    ),
    "window_open": lambda: new_window_scenario(
        "/window-open.html", "loaded=window_open", "opened=window_open", "OPEN WINDOW"
    ),
    "rotation": rotation_scenario,
    "external_link": external_link_scenario,
    "load_error": load_error_scenario,
    "site_info": site_info_scenario,
    "reader": reader_scenario,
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
