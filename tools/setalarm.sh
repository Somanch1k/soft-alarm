# Проверка: поставить один будильник через N секунд. setalarm.sh N '{"task":3}'
cd /c/SoftAlarm; A=tools/sdk/platform-tools/adb.exe; export PYTHONUTF8=1 MSYS_NO_PATHCONV=1; mkdir -p build
$A shell am force-stop ru.softalarm
python -c "
import time,json,html,sys
n=int(time.time()*1000)
a=dict(id=70,exactAt=n+int(sys.argv[1])*1000,savedAt=n-3600000,rampMin=0,volume=60,label='Проба'); a.update(json.loads(sys.argv[2]))
open('build/p.xml','w',encoding='utf8').write('<?xml version=\"1.0\" encoding=\"utf-8\"?><map><int name=\"nextId\" value=\"90\" /><string name=\"alarms\">'+html.escape(json.dumps([a]))+'</string></map>')" "$1" "$2"
P=/data/user_de/0/ru.softalarm/shared_prefs/softalarm.xml; $A push build/p.xml $P >/dev/null 2>&1; $A shell "chown \$(stat -c %u:%g /data/user_de/0/ru.softalarm) $P; restorecon $P" 2>/dev/null
$A shell am start -W -n ru.softalarm/.MainActivity >/dev/null
