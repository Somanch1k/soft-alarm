"""Имитация часов: 100 минут спокойного сна, затем движение и рост пульса. python watchsim.py calm|light"""
import json, sys, time, urllib.request, random
random.seed(1); now = int(time.time() // 60); e = [[now - i, 3 + random.randint(0, 3), 54 + random.randint(0, 2), 50] for i in range(100, 0, -1)]
if sys.argv[1] == "light": e = [[now, 60, 61, 40]]; e = [[now - 1, 45, 60, 42]] + e if False else e
q = urllib.request.Request("http://127.0.0.1:47255/", json.dumps({"e": e, "bat": 77}).encode(), {"X-SoftAlarm": "1", "Content-Type": "application/json"})
print(urllib.request.urlopen(q, timeout=8).read().decode())
