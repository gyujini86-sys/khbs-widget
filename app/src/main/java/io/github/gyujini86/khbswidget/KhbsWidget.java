package io.github.gyujini86.khbswidget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

public class KhbsWidget extends AppWidgetProvider {
    static final String ACTION_REFRESH = "io.github.gyujini86.khbswidget.REFRESH";

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle newOptions) {
        final Context app = c.getApplicationContext();
        final PendingResult pr = goAsync();
        new Thread(() -> {
            try { Updater.render(app, m, id, false); } finally { pr.finish(); }
        }).start();
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (ACTION_REFRESH.equals(i.getAction())) refresh(c);
    }

    private void refresh(Context c) {
        final Context app = c.getApplicationContext();
        final PendingResult pr = goAsync();
        new Thread(() -> {
            try {
                Updater.renderAll(app, true);
                Updater.fetch(app);
                Updater.renderAll(app, false);
            } finally {
                pr.finish();
            }
        }).start();
    }
}
