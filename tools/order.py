"""Проверка задания «числа по порядку»: python order.py"""
import sys, time; sys.argv = ["ui.py", "none"]
import importlib.util, os
src = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "ui.py"), encoding="utf8").read().split("c = sys.argv")[0]; exec(src)
def tap(x, y): adb("shell", "input", "tap", str(x), str(y))
for r in range(2):
    n = {t: (x, y) for t, x, y in nodes() if len(t) == 1 and t.isdigit()}; print("круг", r + 1, "".join(n))
    tap(*n["5"])  # ошибка не должна ничего ломать
    for i in range(1, 10): tap(*n[str(i)])
    time.sleep(.7)
print([t for t, _, _ in nodes() if t][:8])
