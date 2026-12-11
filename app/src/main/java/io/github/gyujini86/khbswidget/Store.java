package io.github.gyujini86.khbswidget;

import android.content.Context;
import android.content.SharedPreferences;

/** 설정 주소와 마지막으로 받은 요약을 기기에만 저장합니다. */
final class Store {
    private Store() {}
    private static SharedPreferences p(Context c) { return c.getSharedPreferences("khbs", Context.MODE_PRIVATE); }
    static String url(Context c) { return p(c).getString("url", ""); }
    static void setUrl(Context c, String u) { p(c).edit().putString("url", u).apply(); }
    static String cache(Context c) { return p(c).getString("cache", ""); }
    static void setCache(Context c, String json) { p(c).edit().putString("cache", json).putLong("fetched", System.currentTimeMillis()).apply(); }
    static long fetched(Context c) { return p(c).getLong("fetched", 0); }
    static String lastError(Context c) { return p(c).getString("err", ""); }
    static void setError(Context c, String e) { p(c).edit().putString("err", e == null ? "" : e).apply(); }
}
