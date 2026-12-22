import Toybox.Lang;
import Toybox.Sensor;
import Toybox.Math;
import Toybox.Time;
import Toybox.Timer;
import Toybox.System;
import Toybox.Attention;
import Toybox.Communications;
import Toybox.WatchUi;

// Записывает ночь по минутам и передаёт её телефону.
// Минута: [номер минуты с 1970 года, движение, пульс, вариабельность].
class Night {
    const URL = "http://127.0.0.1:47255/";
    const CAP = 720;   // полсуток записи
    const CHUNK = 40;  // минут в одном запросе

    var rows as Array = [];
    var wake as Number = 0;
    var wakeText as String = "";
    var ring as Number = 0;
    var linkedAt as Number = 0;
    var hr as Number = 0;

    private var _timer as Timer.Timer = new Timer.Timer();
    private var _tick as Number = 0;
    private var _every as Number = 60;
    private var _lastTry as Number = 0;
    private var _busy as Boolean = false;
    private var _cmd as String or Null = null;
    private var _min as Number = 0;
    private var _move as Float = 0.0;
    private var _moveN as Number = 0;
    private var _hrSum as Number = 0;
    private var _hrN as Number = 0;
    private var _rr as Number = 0;
    private var _sq as Float = 0.0;
    private var _sqN as Number = 0;
    private var _px as Number = 0;
    private var _py as Number = 0;
    private var _pz as Number = 0;
    private var _have as Boolean = false;
    private var _quiet as Boolean = false;

    function start() as Void {
        _min = Time.now().value() / 60;
        Sensor.setEnabledSensors([Sensor.SENSOR_HEARTRATE] as Array<Sensor.SensorType>);
        Sensor.registerSensorDataListener(method(:onData), {
            :period => 4,
            :accelerometer => { :enabled => true, :sampleRate => 25 },
            :heartBeatIntervals => { :enabled => true }
        });
        _timer.start(method(:onTick), 5000, true);
        send();
    }

    function stop() as Void {
        _timer.stop();
        Sensor.unregisterSensorDataListener();
        Sensor.setEnabledSensors([] as Array<Sensor.SensorType>);
    }

    function onData(d as Sensor.SensorData) as Void {
        var a = d.accelerometerData;
        if (a != null) {
            var x = a.x; var y = a.y; var z = a.z;
            // Среднее изменение ускорения между соседними отсчётами: наклон руки и сила тяжести не мешают
            for (var i = 0; i < x.size(); i++) {
                if (_have) { _move += ((x[i] - _px).abs() + (y[i] - _py).abs() + (z[i] - _pz).abs()).toFloat(); _moveN++; }
                _px = x[i]; _py = y[i]; _pz = z[i]; _have = true;
            }
        }
        var h = d.heartRateData;
        if (h != null) {
            var rr = h.heartBeatIntervals;
            for (var i = 0; i < rr.size(); i++) {
                var v = rr[i];
                if (v > 300 && v < 2000) {
                    // резкие скачки обычно означают пропущенный удар, а не вариабельность
                    if (_rr > 0 && (v - _rr).abs() < 250) { _sq += ((v - _rr) * (v - _rr)).toFloat(); _sqN++; }
                    _rr = v;
                } else { _rr = 0; }
            }
        }
    }

    function onTick() as Void {
        _tick++;
        var info = Sensor.getInfo();
        if (info != null && info.heartRate != null) { hr = info.heartRate as Number; _hrSum += hr; _hrN++; }
        var now = Time.now().value();
        if (now / 60 != _min) { closeMinute(); _min = now / 60; WatchUi.requestUpdate(); }
        // Телефон молчит, а время подъёма прошло: часы вибрируют сами
        if (wake > 0 && ring == 0 && now >= wake && now < wake + 600 && now - linkedAt > 180) { ring = 100; WatchUi.requestUpdate(); }
        else if (ring > 0 && now - linkedAt > 180 && (now < wake || now >= wake + 600)) { ring = 0; WatchUi.requestUpdate(); }
        if (ring >= 60 && !_quiet) { buzz(); }
        if (now - _lastTry >= _every) { send(); }
    }

    private function closeMinute() as Void {
        var act = _moveN > 0 ? (_move / _moveN).toNumber() : 0;
        var h = _hrN > 0 ? _hrSum / _hrN : 0;
        var v = _sqN > 5 ? Math.sqrt(_sq / _sqN).toNumber() : 0;
        rows.add([_min, act, h, v]);
        if (rows.size() > CAP) { rows = rows.slice(rows.size() - CAP, null); }
        _move = 0.0; _moveN = 0; _hrSum = 0; _hrN = 0; _sq = 0.0; _sqN = 0;
    }

    private function buzz() as Void {
        if (Attention has :vibrate) {
            var p = ring >= 100 ? 100 : 25 + (ring - 60);
            Attention.vibrate([new Attention.VibeProfile(p, 500), new Attention.VibeProfile(0, 400), new Attention.VibeProfile(p, 500)] as Array<Attention.VibeProfile>);
        }
    }

    // Кнопка START во время звонка: телефон откладывает будильник, часы сразу замолкают
    function snooze() as Void {
        if (ring == 0) { return; }
        _quiet = true; _cmd = "snooze"; _busy = false; send();
    }

    function send() as Void {
        if (_busy) { return; }
        _busy = true; _lastTry = Time.now().value();
        var body = { "e" => rows.size() > CHUNK ? rows.slice(0, CHUNK) : rows, "bat" => System.getSystemStats().battery.toNumber() };
        if (_cmd != null) { body.put("cmd", _cmd as String); }
        Communications.makeWebRequest(URL, body as Dictionary, {
            :method => Communications.HTTP_REQUEST_METHOD_POST,
            :headers => { "Content-Type" => Communications.REQUEST_CONTENT_TYPE_JSON, "X-SoftAlarm" => "1" },
            :responseType => Communications.HTTP_RESPONSE_CONTENT_TYPE_JSON
        }, method(:onReply));
    }

    function onReply(code as Number, r as Dictionary or String or Toybox.PersistedContent.Iterator or Null) as Void {
        _busy = false;
        if (code != 200 || !(r instanceof Dictionary)) { pace(); WatchUi.requestUpdate(); return; }
        linkedAt = Time.now().value(); _cmd = null;
        var ack = num(r["ack"]);
        var i = 0;
        while (i < rows.size() && (rows[i] as Array)[0] as Number <= ack) { i++; }
        if (i > 0) { rows = rows.slice(i, null); }
        ring = num(r["ring"]); if (ring == 0) { _quiet = false; }
        wake = num(r["wake"]); wakeText = r["t"] instanceof String ? r["t"] as String : "";
        pace();
        WatchUi.requestUpdate();
        if (rows.size() > CHUNK / 2) { send(); }
    }

    // Днём и в начале ночи связь редкая, чтобы беречь батарею. За два часа до подъёма раз в минуту.
    private function pace() as Void {
        var left = wake - Time.now().value();
        _every = ring > 0 ? 15 : wake > 0 && left > 7800 ? 600 : 60;
    }

    private function num(v) as Number { return v instanceof Number ? v : v instanceof Long ? v.toNumber() : 0; }
}
