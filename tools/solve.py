import subprocess, re, time, os
A = os.path.abspath("tools/sdk/platform-tools/adb.exe")
def run(*a): return subprocess.run(["python", "tools/ui.py", *a], capture_output=True, text=True, encoding="utf8").stdout
for k in range(3):
    m = re.search(r"(\d+) \+ (\d+) = ", run("texts")); print(m[0]); x = subprocess.run([A, "exec-out", "cat", "/sdcard/u.xml"], capture_output=True).stdout.decode("utf8")
    for c in str(int(m[1]) + int(m[2])):
        b = list(map(int, re.search(r'text="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % c, x).groups())); subprocess.run([A, "shell", "input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2)])
    run("tap", "Готово"); time.sleep(.4)
print(run("texts"))
