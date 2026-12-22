package ru.softalarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Перезагрузка, обновление, смена времени или пояса: будильники надо поставить заново. */
public class SystemReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { Scheduler.all(c); }
}
