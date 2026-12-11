package io.github.gyujini86.khbswidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

final class Updater {
    private Updater() {}

    static final String DASHBOARD = "https://claude.ai/artifact/4Stw3AwdyRXPAd3DDfYMgZ";
    private static final int MUT = 0xFF8A9890, ACC = 0xFF6CB4EE, PINK = 0xFFE58BC0, WARN = 0xFFE8C15A, MINT = 0xFF7FD1A0;
    private static final TimeZone KST = TimeZone.getTimeZone("Asia/Seoul");

    /** 주소에서 새 요약을 받아 저장합니다. 성공하면 true. 네트워크라 백그라운드에서만 부릅니다. */
    static boolean fetch(Context c) {
        String u = Store.url(c);
        if (u.isEmpty()) { Store.setError(c, "설정 전"); return false; }
        HttpURLConnection con = null;
        try {
            URL url = new URL(u);
            for (int hop = 0; hop < 5; hop++) {
                con = (HttpURLConnection) url.openConnection();
                con.setConnectTimeout(15000);
                con.setReadTimeout(30000);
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

    /** 모든 위젯을 다시 그립니다. loading이면 시각 자리에 '읽는 중'을 띄웁니다. */
    static void renderAll(Context c, boolean loading) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, KhbsWidget.class));
        if (ids.length == 0) return;
        RemoteViews v = build(c, loading);
        m.updateAppWidget(ids, v);
    }

    static RemoteViews build(Context c, boolean loading) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse(DASHBOARD));
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 1, open, flags));
        Intent r = new Intent(c, KhbsWidget.class).setAction(KhbsWidget.ACTION_REFRESH);
        v.setOnClickPendingIntent(R.id.refresh, PendingIntent.getBroadcast(c, 2, r, flags));

        String json = Store.cache(c);
        if (json.isEmpty()) {
            boolean noUrl = Store.url(c).isEmpty();
            v.setTextViewText(R.id.at, loading ? "읽는 중…" : "");
            v.setTextViewText(R.id.events, noUrl ? "설정 링크를 한 번 눌러 주세요" : (loading ? "읽는 중…" : "↻를 눌러 주세요"));
            v.setTextViewText(R.id.todo, "");
            v.setTextViewText(R.id.foot, Store.lastError(c));
            return v;
        }
        try {
            JSONObject o = new JSONObject(json);
            String err = Store.lastError(c);
            String at = loading ? "읽는 중…" : hm(Store.fetched(c)) + (err.isEmpty() ? "" : " · 연결 실패");
            v.setTextViewText(R.id.at, at);

            JSONObject k = o.optJSONObject("khbs");
            if (k != null) {
                v.setTextViewText(R.id.k1, comma(k.optLong("subs")));
                v.setTextViewText(R.id.k2, "₩" + man(k.optLong("revMonth")));
            }
            JSONArray ch = o.optJSONArray("ch");
            long views = 0;
            SpannableStringBuilder foot = new SpannableStringBuilder();
            if (ch != null) {
                for (int i = 0; i < ch.length(); i++) {
                    JSONObject x = ch.getJSONObject(i);
                    views += x.optLong("views");
                    String re = x.optString("resEnd");
                    if (!re.isEmpty()) {
                        if (foot.length() == 0) span(foot, "예약 끝  ", MINT);
                        else foot.append(" · ");
                        foot.append(x.optString("n")).append(' ');
                        int left = daysFromToday(re);
                        span(foot, md(re), left <= 7 ? PINK : 0xFFE4EBE6);
                    }
                }
            }
            v.setTextViewText(R.id.k3, man(views));
            String sync = o.optString("sync");
            if (!sync.isEmpty()) {
                if (foot.length() > 0) foot.append("  ");
                span(foot, "유튜브 동기화 " + sync.replaceFirst("^\\d{4}-\\d{2}-\\d{2} ", ""), MUT);
            }
            v.setTextViewText(R.id.foot, foot);

            v.setTextViewText(R.id.events, events(o.optJSONArray("events")));
            v.setTextViewText(R.id.todo, todo(o.optJSONArray("todo")));
        } catch (Exception e) {
            v.setTextViewText(R.id.foot, "표시 오류: " + e.getMessage());
        }
        return v;
    }

    private static CharSequence events(JSONArray a) throws Exception {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (a == null || a.length() == 0) { span(sb, "7일 안 일정 없음", MUT); return sb; }
        String today = ymd(0), tomorrow = ymd(1);
        int shown = 0;
        String lastDay = "";
        for (int i = 0; i < a.length() && shown < 7; i++) {
            JSONObject e = a.getJSONObject(i);
            String d = e.optString("d");
            if (d.compareTo(today) < 0) d = today;
            if (sb.length() > 0) sb.append('\n');
            String day = d.equals(today) ? "오늘" : d.equals(tomorrow) ? "내일" : md(d) + " " + wd(d);
            span(sb, (day.equals(lastDay) ? pad(day) : day) + "  ", d.equals(today) ? PINK : ACC);
            lastDay = day;
            String t = e.optString("t");
            if (!t.isEmpty()) span(sb, t + " ", MUT);
            sb.append(e.optString("title"));
            String end = e.optString("end");
            if (!end.isEmpty() && end.compareTo(d) > 0) span(sb, " ~" + md(end), MUT);
            shown++;
        }
        if (a.length() > shown) { sb.append('\n'); span(sb, "외 " + (a.length() - shown) + "건", MUT); }
        return sb;
    }

    private static CharSequence todo(JSONArray a) throws Exception {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (a == null || a.length() == 0) { span(sb, "남은 할 일 없음", MUT); return sb; }
        int shown = 0;
        for (int i = 0; i < a.length() && shown < 7; i++) {
            JSONObject t = a.getJSONObject(i);
            if (sb.length() > 0) sb.append('\n');
            span(sb, "□ ", PINK);
            sb.append(t.optString("item"));
            String due = t.optString("due");
            if (due.matches("\\d{4}-\\d{2}-\\d{2}")) {
                int left = daysFromToday(due);
                String lab = left < 0 ? " 지남" : left == 0 ? " 오늘" : " D-" + left;
                span(sb, lab, left <= 3 ? PINK : WARN);
            }
            shown++;
        }
        if (a.length() > shown) { sb.append('\n'); span(sb, "외 " + (a.length() - shown) + "건", MUT); }
        return sb;
    }

    private static void span(SpannableStringBuilder sb, String s, int color) {
        int st = sb.length();
        sb.append(s);
        sb.setSpan(new ForegroundColorSpan(color), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
    private static String pad(String s) { StringBuilder b = new StringBuilder(); for (int i = 0; i < s.length(); i++) b.append("  "); return b.toString(); }
    private static String comma(long n) { return String.format(Locale.KOREA, "%,d", n); }
    private static String man(long n) {
        if (n >= 100000000L) return trim(n / 1e8) + "억";
        if (n >= 10000L) return trim(n / 1e4) + "만";
        return comma(n);
    }
    private static String trim(double d) {
        String s = String.format(Locale.US, d >= 100 ? "%.0f" : "%.1f", d);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }
    private static String ymd(int addDays) {
        Calendar cal = Calendar.getInstance(KST);
        cal.add(Calendar.DAY_OF_MONTH, addDays);
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(KST);
        return f.format(cal.getTime());
    }
    private static String md(String ymd) {
        String[] p = ymd.split("-");
        if (p.length < 3) return ymd;
        return Integer.parseInt(p[1]) + "/" + Integer.parseInt(p[2]);
    }
    private static String wd(String ymd) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            f.setTimeZone(KST);
            Calendar cal = Calendar.getInstance(KST);
            cal.setTime(f.parse(ymd));
            return "일월화수목금토".substring(cal.get(Calendar.DAY_OF_WEEK) - 1, cal.get(Calendar.DAY_OF_WEEK));
        } catch (Exception e) { return ""; }
    }
    private static int daysFromToday(String ymd) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            f.setTimeZone(KST);
            long a = f.parse(ymd(0)).getTime(), b = f.parse(ymd).getTime();
            return (int) Math.round((b - a) / 86400000.0);
        } catch (Exception e) { return 99; }
    }
    private static String hm(long ms) {
        if (ms == 0) return "";
        SimpleDateFormat f = new SimpleDateFormat("M/d HH:mm", Locale.US);
        f.setTimeZone(KST);
        return f.format(new Date(ms));
    }
}
