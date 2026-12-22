import Toybox.Application;
import Toybox.Graphics;
import Toybox.Lang;
import Toybox.System;
import Toybox.Time;
import Toybox.WatchUi;

class SoftAlarmApp extends Application.AppBase {
    var night as Night = new Night();
    function initialize() { AppBase.initialize(); }
    function onStart(state as Dictionary?) as Void { night.start(); }
    function onStop(state as Dictionary?) as Void { night.stop(); }
    function getInitialView() { return [new NightView(night), new NightDelegate(night)]; }
}

class NightView extends WatchUi.View {
    private var _n as Night;
    function initialize(n as Night) { View.initialize(); _n = n; }

    private function s(id as ResourceId) as String { return WatchUi.loadResource(id) as String; }

    function onUpdate(dc as Graphics.Dc) as Void {
        var w = dc.getWidth(); var h = dc.getHeight(); var c = Graphics.TEXT_JUSTIFY_CENTER | Graphics.TEXT_JUSTIFY_VCENTER;
        var loud = _n.ring >= 60;
        dc.setColor(Graphics.COLOR_BLACK, loud ? 0xFFAA55 : Graphics.COLOR_BLACK); dc.clear();
        var main = loud ? Graphics.COLOR_BLACK : Graphics.COLOR_WHITE; var dim = loud ? Graphics.COLOR_BLACK : Graphics.COLOR_LT_GRAY;
        var t = System.getClockTime();
        dc.setColor(main, Graphics.COLOR_TRANSPARENT);
        dc.drawText(w / 2, h * 40 / 100, Graphics.FONT_NUMBER_HOT, t.hour.format("%02d") + ":" + t.min.format("%02d"), c);
        dc.setColor(dim, Graphics.COLOR_TRANSPARENT);
        var linked = _n.linkedAt > 0 && Time.now().value() - _n.linkedAt < 400;
        if (loud) {
            dc.drawText(w / 2, h * 66 / 100, Graphics.FONT_SMALL, s(Rez.Strings.Rise), c);
            dc.drawText(w / 2, h * 80 / 100, Graphics.FONT_XTINY, s(Rez.Strings.Snooze), c);
            return;
        }
        dc.setColor(0xFFAA55, Graphics.COLOR_TRANSPARENT);
        dc.drawText(w / 2, h * 66 / 100, Graphics.FONT_SMALL, _n.wake > 0 ? s(Rez.Strings.Wake) + " " + _n.wakeText : _n.linkedAt > 0 ? s(Rez.Strings.NoAlarm) : s(Rez.Strings.Later), c);
        dc.setColor(dim, Graphics.COLOR_TRANSPARENT);
        dc.drawText(w / 2, h * 80 / 100, Graphics.FONT_XTINY, linked ? s(Rez.Strings.Linked) : _n.linkedAt > 0 ? s(Rez.Strings.Later) : s(Rez.Strings.NoLink), c);
        dc.drawText(w / 2, h * 15 / 100, Graphics.FONT_XTINY, _n.hr > 0 ? "HR " + _n.hr : "--", c);
    }
}

class NightDelegate extends WatchUi.BehaviorDelegate {
    private var _n as Night;
    function initialize(n as Night) { BehaviorDelegate.initialize(); _n = n; }
    function onSelect() as Boolean { if (_n.ring > 0) { _n.snooze(); } else { _n.send(); } return true; }
    // Случайное нажатие ночью не должно закрыть запись
    function onBack() as Boolean {
        WatchUi.pushView(new WatchUi.Confirmation(WatchUi.loadResource(Rez.Strings.Quit) as String), new QuitDelegate(), WatchUi.SLIDE_IMMEDIATE);
        return true;
    }
}

class QuitDelegate extends WatchUi.ConfirmationDelegate {
    function initialize() { ConfirmationDelegate.initialize(); }
    function onResponse(r as WatchUi.Confirm) as Boolean { if (r == WatchUi.CONFIRM_YES) { System.exit(); } return true; }
}
