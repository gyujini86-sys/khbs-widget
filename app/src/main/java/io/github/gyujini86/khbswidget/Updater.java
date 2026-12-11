package io.github.gyujini86.khbswidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

final class Updater {
    private Updater() {}

    static final String DASHBOARD = "https://claude.ai/artifact/4Stw3AwdyRXPAd3DDfYMgZ";

    /** 주소에서 새 요약을 받아 저장합니다. 네트워크라 백그라운드에서만 부릅니다. */
    static boolean fetch(Context c) {
        String u = Store.url(c);
        if (u.isEmpty()) { Store.setError(c, "설정 전"); return false; }
        HttpURLConnection con = null;
        try {
            URL url = new URL(u);
            for (int hop = 0; hop < 5; hop++) {
                con = (HttpURLConnection) url.openConnection();
                con.setConnectTimeout(15000);
                con.setReadTimeout(40000);
                con.setInstanceFollowRedirects(false);
                int code = con.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = con.getHeaderField("Location");
                    con.disconnect();
                    if (loc == null) break;
                    url = new URL(url, loc);
                    continue;
                }
                if (code != 200) throw new Exception("HTTP " + code);
                InputStream in = con.getInputStream();
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                String body = bo.toString("UTF-8");
                JSONObject o = new JSONObject(body);
                if (!o.optBoolean("ok")) throw new Exception(o.optString("error", "응답 오류"));
                Store.setCache(c, body);
                Store.setError(c, "");
                return true;
            }
            throw new Exception("주소 이동이 너무 많음");
        } catch (Exception e) {
            Store.setError(c, e.getMessage() == null ? e.toString() : e.getMessage());
            return false;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    static void renderAll(Context c, boolean loading) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, KhbsWidget.class));
        for (int id : ids) render(c, m, id, loading);
    }

    static void render(Context c, AppWidgetManager m, int id, boolean loading) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 1,
                new Intent(Intent.ACTION_VIEW, Uri.parse(DASHBOARD)), flags));
        v.setOnClickPendingIntent(R.id.refresh, PendingIntent.getBroadcast(c, 2,
                new Intent(c, KhbsWidget.class).setAction(KhbsWidget.ACTION_REFRESH), flags));

        String json = Store.cache(c);
        if (json.isEmpty()) {
            v.setViewVisibility(R.id.hint, View.VISIBLE);
            v.setTextViewText(R.id.hint, Store.url(c).isEmpty()
                    ? "KHBS 위젯 앱을 열어 설정 주소를 저장해 주세요"
                    : (loading ? "KHBS 현황 불러오는 중…" : "↻ 를 눌러 다시 불러오세요\n" + Store.lastError(c)));
            m.updateAppWidget(id, v);
            return;
        }
        JSONObject o;
        try { o = new JSONObject(json); } catch (Exception e) { o = null; }

        int[] size = sizePx(c, m, id);
        String status;
        if (loading) status = "읽는 중…";
        else {
            SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("Asia/Seoul"));
            String sync = o != null ? o.optString("sync") : "";
            sync = sync.replaceFirst("^\\d{4}-\\d{2}-\\d{2} ", "");
            status = f.format(new Date(Store.fetched(c))) + " 갱신" + (sync.isEmpty() ? "" : " · 유튜브 " + sync)
                    + (Store.lastError(c).isEmpty() ? "" : " · 연결 실패");
        }
        Bitmap b = BoardRenderer.render(c, size[0], size[1], o, status);
        v.setViewVisibility(R.id.hint, View.GONE);
        v.setImageViewBitmap(R.id.board, b);
        m.updateAppWidget(id, v);
    }

    /** 위젯 실제 크기(px). 가로 화면이면 최대 폭·최소 높이, 세로면 최소 폭·최대 높이를 씁니다. 비트맵 한도를 넘지 않게 줄입니다. */
    static int[] sizePx(Context c, AppWidgetManager m, int id) {
        Bundle op = m.getAppWidgetOptions(id);
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        boolean land = c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int wDp = land ? op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH) : op.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        int hDp = land ? op.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) : op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        if (wDp <= 0) wDp = 800;
        if (hDp <= 0) hDp = 500;
        float w = wDp * dm.density, h = hDp * dm.density;
        // 원격 비트맵 한도(화면 바이트 x1.5) 안쪽으로
        double limit = dm.widthPixels * (double) dm.heightPixels * 1.2;
        double area = w * (double) h;
        if (area > limit) { double k = Math.sqrt(limit / area); w *= k; h *= k; }
        return new int[]{Math.max(200, Math.round(w)), Math.max(150, Math.round(h))};
    }
}
