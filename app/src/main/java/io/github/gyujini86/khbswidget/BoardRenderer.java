package io.github.gyujini86.khbswidget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** 시안 B(스코어보드)를 캔버스에 그대로 그립니다. 논리 폭 1280 기준으로 그리고 위젯 크기에 맞춰 키웁니다. */
final class BoardRenderer {
    private BoardRenderer() {}

    static final float W = 1280f;
    private static final TimeZone KST = TimeZone.getTimeZone("Asia/Seoul");

    // KHBS 색
    private static final int BG = 0xFF0A0A0A, INK = 0xFFF4EEE2, BODY = 0xFFD8D1C4, MUTED = 0xFFA8A196,
            LINE = 0xFF3A3631, PAST = 0xFF57524A, PAST_TXT = 0xFF6B655C, RED = 0xFFD9483B,
            TILE = 0xFF141312, ROW = 0xFF121110, GRID = 0xFF1E1D1B, TODAY_BG = 0xFF1A1110,
            BLUE = 0xFF7FB8E8, LAV = 0xFFA99BF0, GOLD = 0xFFF0C987, PINK = 0xFFE89BC4;

    private static final Map<String, Integer> CH = new HashMap<>();
    private static final Map<String, Integer> CAL = new HashMap<>();
    static {
        CH.put("얼탱이", 0xFFE6A23C); CH.put("우주최초", 0xFF56B4E9); CH.put("말아빠", 0xFFE89BC4);
        CH.put("뽕국뽕", 0xFFF0E27A); CH.put("마음에 심는 말씀", 0xFFA99BF0); CH.put("카운티드", 0xFFB8B0A2); CH.put("인생한편", 0xFF8FD18A);
        CAL.put("개인", BLUE); CAL.put("한큐", LAV); CAL.put("KHBS", RED); CAL.put("가족", GOLD); CAL.put("공휴일", PINK);
    }

    private static Typeface mont500, mont600, mont700, kr400, kr500, kr700;
    private static Bitmap logo;

    private static void initFonts(Context c) {
        if (kr400 != null) return;
        mont500 = mont(c, 500); mont600 = mont(c, 600); mont700 = mont(c, 700);
        Typeface base = Typeface.create("sans-serif", Typeface.NORMAL);
        if (Build.VERSION.SDK_INT >= 28) {
            kr400 = Typeface.create(base, 400, false);
            kr500 = Typeface.create(base, 500, false);
            kr700 = Typeface.create(base, 700, false);
        } else {
            kr400 = base; kr500 = Typeface.create("sans-serif-medium", Typeface.NORMAL); kr700 = Typeface.create(base, Typeface.BOLD);
        }
        try (InputStream in = c.getAssets().open("khbs-logo-cream.png")) {
            logo = BitmapFactory.decodeStream(in);
        } catch (Exception ignored) { logo = null; }
    }

    private static Typeface mont(Context c, int weight) {
        try {
            Typeface t = new Typeface.Builder(c.getAssets(), "Montserrat.ttf")
                    .setFontVariationSettings("'wght' " + weight).build();
            if (t != null) return t;
        } catch (Exception ignored) { }
        return Typeface.create("sans-serif", weight >= 600 ? Typeface.BOLD : Typeface.NORMAL);
    }

    private final static Paint P = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);

    private static Paint p(float size, int color, Typeface tf) {
        P.reset();
        P.setFlags(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        P.setTextSize(size); P.setColor(color); P.setTypeface(tf); P.setLetterSpacing(0f);
        return P;
    }

    private static void rect(Canvas c, float l, float t, float r, float b, int color) {
        P.reset(); P.setColor(color); P.setStyle(Paint.Style.FILL); c.drawRect(l, t, r, b, P);
    }

    private static void stroke(Canvas c, float l, float t, float r, float b, int color, float w) {
        P.reset(); P.setAntiAlias(true); P.setColor(color); P.setStyle(Paint.Style.STROKE); P.setStrokeWidth(w);
        c.drawRect(l + w / 2, t + w / 2, r - w / 2, b - w / 2, P);
    }

    private static float text(Canvas c, String s, float x, float y, float size, int color, Typeface tf, boolean right) {
        Paint pa = p(size, color, tf);
        float w = pa.measureText(s);
        c.drawText(s, right ? x - w : x, y, pa);
        return w;
    }

    private static String fit(String s, float size, Typeface tf, float max) {
        Paint pa = p(size, 0, tf);
        if (pa.measureText(s) <= max) return s;
        String e = "…";
        int n = s.length();
        while (n > 0 && pa.measureText(s.substring(0, n) + e) > max) n--;
        return s.substring(0, n) + e;
    }

    /** 공백 기준으로 줄을 나누고, 한 단어가 너무 길면 글자 단위로 자릅니다. */
    private static List<String> wrap(String s, float size, Typeface tf, float max, int maxLines) {
        Paint pa = p(size, 0, tf);
        List<String> lines = new ArrayList<>();
        String[] words = s.split(" ");
        StringBuilder cur = new StringBuilder();
        for (String w : words) {
            String trial = cur.length() == 0 ? w : cur + " " + w;
            if (pa.measureText(trial) <= max) { cur.setLength(0); cur.append(trial); continue; }
            if (cur.length() > 0) { lines.add(cur.toString()); cur.setLength(0); }
            String rest = w;
            while (pa.measureText(rest) > max && rest.length() > 1) {
                int n = rest.length();
                while (n > 1 && pa.measureText(rest.substring(0, n)) > max) n--;
                lines.add(rest.substring(0, n)); rest = rest.substring(n);
            }
            cur.append(rest);
        }
        if (cur.length() > 0) lines.add(cur.toString());
        if (lines.size() > maxLines) {
            List<String> cut = new ArrayList<>(lines.subList(0, maxLines));
            cut.set(maxLines - 1, fit(cut.get(maxLines - 1) + "…", size, tf, max));
            return cut;
        }
        return lines;
    }

    /** 칸 폭에 맞을 때까지 글자 크기를 줄입니다(최소 minSize). */
    private static float fitSize(String s, float size, float minSize, Typeface tf, float max, float spacing) {
        Paint pa = p(size, 0, tf); pa.setLetterSpacing(spacing);
        float w = pa.measureText(s);
        if (w <= max) return size;
        return Math.max(minSize, size * max / w);
    }

    private static String comma(long n) { return String.format(Locale.KOREA, "%,d", n); }

    static synchronized Bitmap render(Context ctx, int wPx, int hPx, JSONObject o, String status) {
        initFonts(ctx);
        if (wPx < 200) wPx = 200;
        if (hPx < 150) hPx = 150;
        boolean portrait = hPx > wPx * 1.2f;
        float LW = portrait ? WP : W;
        float minH = portrait ? 1250f : 620f;
        float s = wPx / LW;
        float H = hPx / s;
        if (H < minH) { s = hPx / minH; H = minH; }
        Bitmap bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(BG);
        float offX = (wPx - LW * s) / 2f;
        c.translate(offX, 0);
        c.scale(s, s);
        try {
            if (portrait) drawPortrait(c, H, o, status); else draw(c, H, o, status);
        } catch (Exception e) {
            text(c, "표시 오류: " + e.getMessage(), 28, 200, 22, PINK, kr400, false);
        }
        return bmp;
    }

    /** 폰(세로로 긴 화면)용: 논리 폭 720. 머리 → 숫자 3×2 → 달력 → 6채널·할 일. */
    static final float WP = 720f;

    private static void drawPortrait(Canvas c, float H, JSONObject o, String status) throws Exception {
        final float L = 28, R = WP - 28;
        Calendar now = Calendar.getInstance(KST);
        SimpleDateFormat ymd = new SimpleDateFormat("yyyy-MM-dd", Locale.US); ymd.setTimeZone(KST);
        String today = ymd.format(now.getTime());

        Paint lab = p(19, MUTED, mont600); lab.setLetterSpacing(0.16f);
        c.drawText("KHBS", L, 42, lab);
        lab.setColor(INK); c.drawText("DAILY BOARD", L, 68, lab);
        stroke(c, R - 42, 28, R, 70, LINE, 1);
        drawRefresh(c, R - 21, 49);
        if (logo != null) {
            float lh = 28, lw = lh * logo.getWidth() / logo.getHeight();
            float x = R - 42 - 16;
            c.drawBitmap(logo, null, new RectF(x - lw, 35, x, 35 + lh), new Paint(Paint.FILTER_BITMAP_FLAG));
        }
        String[] days = {"일", "월", "화", "수", "목", "금", "토"};
        String dateStr = now.get(Calendar.YEAR) + "년 " + (now.get(Calendar.MONTH) + 1) + "월 " + now.get(Calendar.DAY_OF_MONTH) + "일 " + days[now.get(Calendar.DAY_OF_WEEK) - 1] + "요일";
        text(c, dateStr, L, 104, 20, BODY, kr400, false);
        text(c, fit(status, 16, kr400, R - L - 260), R, 104, 16, MUTED, kr400, true);

        float top = 122, th = 88, gap = 8;
        drawKpis(c, o, L, R, top, 3, th, gap, 30, 15);
        float kpiB = top + th * 2 + gap;

        // 아래 6채널·할 일 블록 높이(가로판과 같은 그리기 코드 사용)
        JSONArray ch = o != null ? o.optJSONArray("ch") : null;
        int nCh = ch != null ? ch.length() : 6;
        JSONArray todo = o != null ? o.optJSONArray("todo") : null;
        int nTodo = todo != null ? Math.min(todo.length(), 3) : 1;
        float rightH = 70 + nCh * 60 + 14 + 68 + Math.max(1, nTodo) * 32;
        float calT = kpiB + 22, calB = H - 22 - rightH - 18;
        if (calB - calT < 300) calB = calT + 300;
        drawCalendar(c, L, R, calT, calB, o, today);
        drawRight(c, L, R, calB + 18, H - 22, o);
    }

    /** 위 숫자 칸들. cols 칸씩 줄을 바꿉니다. */
    private static void drawKpis(Canvas c, JSONObject o, float L, float R, float top, int cols, float th, float gap, float vSize, float lSize) {
        JSONObject k = o != null ? o.optJSONObject("khbs") : null;
        JSONObject web = o != null ? o.optJSONObject("web") : null;
        String[][] kpi = {
                {k != null ? comma(k.optLong("subs")) : "—", "KHBS 구독자"},
                {k != null && !k.isNull("yViews") ? "+" + comma(k.optLong("yViews")) : "집계 중", "KHBS 어제 조회"},
                {k != null ? "₩" + comma(k.optLong("revMonth")) : "—", "KHBS 이달 수입"},
                {k != null ? "₩" + comma(k.optLong("revLast")) : "—", "KHBS 지난달 수입"},
                {o != null && o.has("chY") && !o.isNull("chY") ? "+" + comma(o.optLong("chY")) : "—", "채널 어제 조회"},
                {web != null && !web.isNull("yUsers") ? comma(web.optLong("yUsers")) + (web.has("totalUsers") && !web.isNull("totalUsers") ? " (" + comma(web.optLong("totalUsers")) + ")" : "") : "—", "홈페이지 어제 방문 (누적)"}};
        int[] kc = {RED, BLUE, GOLD, GOLD, BLUE, PINK};
        int[] vc = {INK, BLUE, GOLD, GOLD, BLUE, PINK};
        float tw = (R - L - gap * (cols - 1)) / cols;
        for (int i = 0; i < 6; i++) {
            float l = L + (i % cols) * (tw + gap), t = top + (i / cols) * (th + gap);
            rect(c, l, t, l + tw, t + th, TILE);
            rect(c, l, t, l + tw, t + 3, kc[i]);
            String v = kpi[i][0];
            if (v.startsWith("집계")) text(c, v, l + 14, t + th * 0.54f, vSize * 0.72f, vc[i], kr500, false);
            else {
                float fs = fitSize(v, vSize, vSize * 0.55f, mont600, tw - 26, 0f);
                text(c, fit(v, fs, mont600, tw - 26), l + 14, t + th * 0.56f, fs, vc[i], mont600, false);
            }
            text(c, fit(kpi[i][1], lSize, kr400, tw - 26), l + 14, t + th * 0.87f, lSize, MUTED, kr400, false);
        }
    }

    private static void draw(Canvas c, float H, JSONObject o, String status) throws Exception {
        final float L = 34, R = W - 34;
        Calendar now = Calendar.getInstance(KST);
        SimpleDateFormat ymd = new SimpleDateFormat("yyyy-MM-dd", Locale.US); ymd.setTimeZone(KST);
        String today = ymd.format(now.getTime());

        // ── 머리
        Paint lab = p(21, MUTED, mont600); lab.setLetterSpacing(0.16f);
        c.drawText("KHBS", L, 48, lab);
        lab.setColor(INK); c.drawText("DAILY BOARD", L, 76, lab);
        float labW = lab.measureText("DAILY BOARD");
        String[] days = {"일", "월", "화", "수", "목", "금", "토"};
        String dateStr = now.get(Calendar.YEAR) + "년 " + (now.get(Calendar.MONTH) + 1) + "월 " + now.get(Calendar.DAY_OF_MONTH) + "일 " + days[now.get(Calendar.DAY_OF_WEEK) - 1] + "요일";
        text(c, dateStr, L + labW + 22, 76, 22, BODY, kr400, false);
        // 오른쪽 끝: 새로고침, 그 왼쪽 로고
        stroke(c, R - 42, 34, R, 76, LINE, 1);
        drawRefresh(c, R - 21, 55);
        float x = R - 42 - 18;
        if (logo != null) {
            float lh = 30, lw = lh * logo.getWidth() / logo.getHeight();
            c.drawBitmap(logo, null, new RectF(x - lw, 40, x, 40 + lh), new Paint(Paint.FILTER_BITMAP_FLAG));
            x -= lw + 24;
        }
        text(c, status, x, 70, 18, MUTED, kr400, true);

        float top = 92, th = 92;
        drawKpis(c, o, L, R, top, 6, th, 10, 36, 18);

        float mainTop = top + th + 22;
        float leftR = L + 600, rightL = leftR + 28;
        drawCalendar(c, L, leftR, mainTop, H - 22, o, today);
        drawRight(c, rightL, R, mainTop, H - 22, o);
    }

    private static void drawRefresh(Canvas c, float cx, float cy) {
        P.reset(); P.setAntiAlias(true); P.setStyle(Paint.Style.STROKE); P.setStrokeWidth(2.4f); P.setColor(BODY);
        RectF r = new RectF(cx - 10, cy - 10, cx + 10, cy + 10);
        c.drawArc(r, -60, 300, false, P);
        P.setStyle(Paint.Style.FILL);
        android.graphics.Path a = new android.graphics.Path();
        float ax = cx + 5f, ay = cy - 8.7f;
        a.moveTo(ax + 6, ay - 1); a.lineTo(ax - 1, ay - 5); a.lineTo(ax, ay + 4); a.close();
        c.drawPath(a, P);
    }

    private static void drawCalendar(Canvas c, float l, float r, float t, float b, JSONObject o, String today) throws Exception {
        int y, m;
        JSONObject mo = o != null ? o.optJSONObject("month") : null;
        Calendar cal = Calendar.getInstance(KST);
        if (mo != null) { y = mo.optInt("y"); m = mo.optInt("m"); } else { y = cal.get(Calendar.YEAR); m = cal.get(Calendar.MONTH) + 1; }
        String[] MON = {"JANUARY", "FEBRUARY", "MARCH", "APRIL", "MAY", "JUNE", "JULY", "AUGUST", "SEPTEMBER", "OCTOBER", "NOVEMBER", "DECEMBER"};

        Paint lab = p(21, BLUE, mont600); lab.setLetterSpacing(0.16f);
        c.drawText("01 CALENDAR", l, t + 20, lab);
        float lw = lab.measureText("01 CALENDAR");
        Paint mp = p(21, INK, mont600); mp.setLetterSpacing(0.06f);
        c.drawText(MON[m - 1], l + lw + 12, t + 20, mp);
        float titleEnd = l + lw + 12 + mp.measureText(MON[m - 1]) + 20;
        // 범례: 제목과 겹치면 글자를 줄이고, 그래도 안 들어가면 그리지 않음
        String[] lg = {"개인", "한큐", "KHBS", "가족", "공휴일"};
        float lgs = 16f;
        for (; lgs >= 12f; lgs -= 1f) {
            float tot = 0;
            for (String g : lg) tot += p(lgs, 0, kr400).measureText(g) + lgs * 0.4f + lgs * 0.7f + lgs * 0.9f;
            if (r - tot >= titleEnd) break;
        }
        if (lgs >= 12f) {
            float lx = r;
            for (int i = lg.length - 1; i >= 0; i--) {
                float w = p(lgs, MUTED, kr400).measureText(lg[i]);
                text(c, lg[i], lx, t + 20, lgs, MUTED, kr400, true);
                lx -= w + lgs * 0.4f;
                rect(c, lx - lgs * 0.7f, t + 20 - lgs * 0.75f, lx, t + 20 - lgs * 0.05f, CAL.get(lg[i]));
                lx -= lgs * 0.7f + lgs * 0.9f;
            }
        }

        float dowY = t + 52;
        float cw = (r - l) / 7f;
        String[] dw = {"일", "월", "화", "수", "목", "금", "토"};
        for (int i = 0; i < 7; i++) text(c, dw[i], l + i * cw + 6, dowY, 17, i == 0 ? PINK : i == 6 ? BLUE : MUTED, kr400, false);

        Calendar first = Calendar.getInstance(KST);
        first.clear(); first.set(y, m - 1, 1);
        int lead = first.get(Calendar.DAY_OF_WEEK) - 1;
        int dim = first.getActualMaximum(Calendar.DAY_OF_MONTH);
        int rows = (int) Math.ceil((lead + dim) / 7.0);
        float gt = dowY + 12, ch = (b - gt) / rows;

        // 날짜별 일정
        Map<Integer, List<JSONObject>> ev = new HashMap<>();
        JSONArray arr = o != null ? o.optJSONArray("events") : null;
        if (arr != null) for (int i = 0; i < arr.length(); i++) {
            JSONObject e = arr.getJSONObject(i);
            String d = e.optString("d");
            if (d.length() < 10) continue;
            int dd = Integer.parseInt(d.substring(8, 10));
            if (!ev.containsKey(dd)) ev.put(dd, new ArrayList<>());
            ev.get(dd).add(e);
        }
        int todayD = today.startsWith(String.format(Locale.US, "%04d-%02d", y, m)) ? Integer.parseInt(today.substring(8, 10)) : -1;

        // 칸 선
        for (int i = 0; i <= rows; i++) rect(c, l, gt + i * ch - 0.5f, r, gt + i * ch + 0.5f, GRID);
        for (int j = 1; j < 7; j++) rect(c, l + j * cw - 0.5f, gt, l + j * cw + 0.5f, b, GRID);

        for (int d = 1; d <= dim; d++) {
            int idx = lead + d - 1, row = idx / 7, colI = idx % 7;
            float cl = l + colI * cw, ct = gt + row * ch;
            boolean past = todayD > 0 && d < todayD;
            boolean isToday = d == todayD;
            boolean holiday = false;
            List<JSONObject> list = ev.get(d);
            if (list != null) for (JSONObject e : list) {
                String tt = e.optString("title");
                if ("공휴일".equals(e.optString("cal")) && !tt.contains("이브") && !tt.contains("그믐날")) holiday = true;
            }
            if (isToday) {
                rect(c, cl, ct, cl + cw, ct + ch, TODAY_BG);
                stroke(c, cl, ct, cl + cw, ct + ch, RED, 2);
            }
            int nc = past ? PAST : isToday ? RED : (colI == 0 || holiday) ? PINK : colI == 6 ? BLUE : BODY;
            text(c, String.valueOf(d), cl + 7, ct + 24, 19, nc, isToday ? mont700 : mont500, false);

            if (list == null) continue;
            float ey = ct + 32, inner = cw - 12;
            for (int i = 0; i < list.size(); i++) {
                JSONObject e = list.get(i);
                Integer kc = CAL.get(e.optString("cal"));
                int col = past ? PAST : (kc != null ? kc : LAV);
                String title = e.optString("t").isEmpty() ? e.optString("title") : e.optString("t") + " " + e.optString("title");
                float avail = ct + ch - 4 - ey;
                int maxLines = (int) ((avail - 8) / 18);
                int remaining = list.size() - i - 1;
                if (remaining > 0 && maxLines > 2) maxLines = 2;
                if (maxLines < 1) {
                    text(c, "+" + (list.size() - i), cl + cw - 8, ct + 24, 16, MUTED, mont600, true);
                    break;
                }
                List<String> ls = wrap(title, 14, kr400, inner - 10, maxLines);
                float bh = ls.size() * 18 + 8;
                int bgc = past ? 0xFF1A1918 : (col & 0x00FFFFFF) | 0x26000000;
                rect(c, cl + 6, ey, cl + 6 + inner, ey + bh, bgc);
                rect(c, cl + 6, ey, cl + 6 + inner, ey + 2, col);
                for (int li = 0; li < ls.size(); li++)
                    text(c, ls.get(li), cl + 11, ey + 19 + li * 18, 14, past ? PAST_TXT : INK, kr400, false);
                ey += bh + 4;
            }
        }
    }

    private static void drawRight(Canvas c, float l, float r, float t, float b, JSONObject o) throws Exception {
        Paint lab = p(21, PINK, mont600); lab.setLetterSpacing(0.16f);
        c.drawText("02 CHANNELS", l, t + 20, lab);
        // 열 위치 (오른쪽부터)
        float[] w = {40, 92, 76, 42, 42, 64};
        float g = 8, pad = 12;
        float[] rx = new float[6];
        float x = r - pad;
        for (int i = 5; i >= 0; i--) { rx[i] = x; x -= w[i] + g; }
        float nameR = x;
        String[] hd = {"구독", "총조회", "어제", "공개", "예약", "예약 끝"};
        float hy = t + 56;
        text(c, "채널", l + pad, hy, 16, MUTED, kr400, false);
        for (int i = 0; i < 6; i++) text(c, hd[i], rx[i], hy, 16, MUTED, kr400, true);

        JSONArray ch = o != null ? o.optJSONArray("ch") : null;
        float ry = hy + 14, rh = 56;
        int n = ch != null ? ch.length() : 0;
        for (int i = 0; i < n; i++) {
            JSONObject e = ch.getJSONObject(i);
            String name = e.optString("n");
            Integer cc0 = CH.get(name);
            int cc = cc0 != null ? cc0 : BODY;
            rect(c, l, ry, r, ry + rh, ROW);
            float mid = ry + rh / 2 + 7;
            rect(c, l + pad, ry + rh / 2 - 5, l + pad + 10, ry + rh / 2 + 5, cc);
            text(c, fit(name, 19, kr500, nameR - (l + pad + 20)), l + pad + 20, mid, 19, cc, kr500, false);
            text(c, comma(e.optLong("subs")), rx[0], mid, 22, INK, mont500, true);
            text(c, comma(e.optLong("views")), rx[1], mid, 20, BODY, mont500, true);
            String yv = e.isNull("y") || !e.has("y") ? "—" : (e.optLong("y") > 0 ? "+" : "") + comma(e.optLong("y"));
            text(c, yv, rx[2], mid, 22, cc, mont500, true);
            text(c, String.valueOf(e.optInt("pub")), rx[3], mid, 22, INK, mont500, true);
            int res = e.optInt("res");
            text(c, String.valueOf(res), rx[4], mid, 22, res > 0 ? INK : PAST, mont500, true);
            String re = e.optString("resEnd");
            if (re.length() >= 10) text(c, re.substring(5, 7) + "." + re.substring(8, 10), rx[5], mid, 20, BODY, mont500, true);
            else text(c, "없음", rx[5], mid, 20, PINK, kr400, true);
            ry += rh + 4;
        }

        float tt = ry + 14;
        rect(c, l, tt, r, tt + 1, LINE);
        Paint lab3 = p(21, GOLD, mont600); lab3.setLetterSpacing(0.16f);
        c.drawText("03 TO DO", l, tt + 34, lab3);
        JSONArray todo = o != null ? o.optJSONArray("todo") : null;
        float ty = tt + 68;
        if (todo == null || todo.length() == 0) {
            text(c, "남은 할 일 없음", l, ty, 20, MUTED, kr400, false);
            return;
        }
        for (int i = 0; i < todo.length(); i++) {
            if (ty > b - 4) {
                text(c, "외 " + (todo.length() - i) + "건", l, ty, 18, MUTED, kr400, false);
                break;
            }
            JSONObject e = todo.getJSONObject(i);
            stroke(c, l, ty - 16, l + 16, ty, GOLD, 1.6f);
            text(c, fit(e.optString("item"), 20, kr400, r - l - 120), l + 26, ty, 20, BODY, kr400, false);
            String due = e.optString("due");
            if (due.length() >= 10) text(c, due.substring(5, 7) + "." + due.substring(8, 10), r, ty, 18, GOLD, mont500, true);
            ty += 32;
        }
    }
}
