package io.github.gyujini86.khbswidget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;

public class KhbsWidget extends AppWidgetProvider {
    static final String ACTION_REFRESH = "io.github.gyujini86.khbswidget.REFRESH";

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (ACTION_REFRESH.equals(i.getAction())) refresh(c);
    }

    private void refresh(Context c) {
        final Context app = c.getApplicationContext();
        final PendingResult pr = goAsync();
        Updater.renderAll(app, true);
        new Thread(() -> {
            try {
                Updater.fetch(app);
                Updater.renderAll(app, false);
            } finally {
                pr.finish();
            }
        }).start();
    }
}
