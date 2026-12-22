cd /c/SoftAlarm; A=tools/sdk/platform-tools/adb.exe; export PYTHONUTF8=1 MSYS_NO_PATHCONV=1
$A shell am force-stop ru.softalarm
python -c "
import time,json,html
n=int(time.time()*1000)
a=[dict(id=50,exactAt=n+240000,savedAt=n-3600000,rampMin=2,smart=True,smartMin=10,volume=60,label='Часы',task=1)]
open('build/p.xml','w',encoding='utf8').write('<?xml version=\"1.0\" encoding=\"utf-8\"?><map><int name=\"nextId\" value=\"60\" /><string name=\"alarms\">'+html.escape(json.dumps(a))+'</string></map>')"
P=/data/user_de/0/ru.softalarm/shared_prefs/softalarm.xml; $A push build/p.xml $P >/dev/null; $A shell "chown \$(stat -c %u:%g /data/user_de/0/ru.softalarm) $P; restorecon $P; rm -f /data/user_de/0/ru.softalarm/files/watch.csv" 2>/dev/null
$A shell input keyevent 224; $A shell wm dismiss-keyguard; $A shell am start -W -n ru.softalarm/.MainActivity >/dev/null; sleep 2; $A shell input keyevent 26; sleep 5
python tools/watchsim.py calm; python tools/watchsim.py light; sleep 4; $A shell dumpsys power | grep -m1 mWakefulness=; python tools/ui.py shot h4
