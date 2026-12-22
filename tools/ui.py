"""Помощник проверки: python tools/ui.py tap "Текст" | shot имя | hold "Текст" мс | texts"""
import re, subprocess, sys, os
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "sdk", "platform-tools", "adb.exe")
def adb(*a): return subprocess.run([A, *a], capture_output=True).stdout
def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/u.xml"); x = adb("exec-out", "cat", "/sdcard/u.xml").decode("utf8", "replace")
    for m in re.finditer(r'text="([^"]*)".*?content-desc="([^"]*)".*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x):
        b = list(map(int, m.groups()[2:])); yield m[1] or m[2], (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
c = sys.argv
if c[1] == "shot": open(os.path.join(os.path.dirname(A), "..", "..", "..", "build", c[2] + ".png"), "wb").write(adb("exec-out", "screencap", "-p"))
elif c[1] == "texts": print(" | ".join(t for t, _, _ in nodes() if t))
else:
    for k in range(6):
        hit = [n for n in nodes() if c[2] in n[0]]
        if hit:
            t, x, y = hit[0]; ms = c[3] if c[1] == "hold" else "60"; adb("shell", "input", "swipe", str(x), str(y), str(x), str(y), ms); print("ok", t, x, y); break
        adb("shell", "input", "swipe", "540", "1600", "540", "500", "300")
    else: print("НЕ НАЙДЕНО", c[2]); sys.exit(1)
