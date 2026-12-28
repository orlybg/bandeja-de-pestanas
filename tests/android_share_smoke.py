from pathlib import Path
import re
import shlex
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "io.github.orlybg.pestanas"
UI_DUMP = "/sdcard/bandeja-share-test.xml"
LINKS = [
    "https://example.org/first",
    "https://example.com/second?q=a%20b",
    "https://example.org/third",
]


def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, timeout=40)


def find_text(expected):
    last_labels = []
    for _ in range(6):
        adb("shell", "uiautomator", "dump", UI_DUMP)
        tree = ET.fromstring(adb("exec-out", "cat", UI_DUMP))
        nodes = list(tree.iter("node"))
        last_labels = [node.get("text") for node in nodes if node.get("text")]
        for node in nodes:
            if node.get("text") == expected:
                return node
        time.sleep(1)
    raise AssertionError(f"Expected {expected!r}. Android displayed {last_labels!r}")


def tap_text(text):
    node = find_text(text)
    left, top, right, bottom = map(int, re.findall(r"\d+", node.attrib["bounds"]))
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))


def main():
    assert Path("app/src/main/AndroidManifest.xml").exists()
    payload = "\n".join(f"{i}. {url}" for i, url in enumerate(LINKS, 1)) + "\n"
    intent = [
        "am", "start", "-W", "-a", "android.intent.action.SEND", "-t", "text/plain",
        "--es", "android.intent.extra.TEXT", payload, "-p", PACKAGE,
    ]
    print(adb("shell", shlex.join(intent)), flush=True)
    tap_text("Guardar 3 enlaces")
    find_text("Se guardaron 3 enlaces y se leyó la copia local.")
    find_text("Guardar respaldo JSON")
    print("Android received and saved all three links.", flush=True)


if __name__ == "__main__":
    main()
