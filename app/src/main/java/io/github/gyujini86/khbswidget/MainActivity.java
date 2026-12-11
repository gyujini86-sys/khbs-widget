package io.github.gyujini86.khbswidget;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private TextView status;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(48, 96, 48, 48);
        root.setBackgroundColor(Color.parseColor("#0B0E0C"));

        TextView title = new TextView(this);
        title.setText("KHBS 현황 위젯");
        title.setTextColor(Color.parseColor("#E4EBE6"));
        title.setTextSize(24);
        root.addView(title);

        status = new TextView(this);
        status.setTextColor(Color.parseColor("#8A9890"));
        status.setTextSize(15);
        status.setPadding(0, 32, 0, 32);
        status.setLineSpacing(8, 1);
        root.addView(status);

        EditText input = new EditText(this);
        input.setHint("설정 링크가 안 열리면 데이터 주소를 여기에 붙여넣기");
        input.setTextColor(Color.parseColor("#E4EBE6"));
        input.setHintTextColor(Color.parseColor("#5C6A62"));
        input.setSingleLine(true);
        root.addView(input);

        Button save = new Button(this);
        save.setText("주소 저장");
        save.setOnClickListener(v -> {
            String u = input.getText().toString().trim();
            if (u.startsWith("khbswidget://")) u = Uri.parse(u).getQueryParameter("u");
            if (u != null && u.startsWith("https://script.google.com/")) {
                Store.setUrl(this, u);
                input.setText("");
                Toast.makeText(this, "설정을 저장했습니다", Toast.LENGTH_SHORT).show();
                refreshNow();
            } else {
                Toast.makeText(this, "https://script.google.com/ 로 시작하는 주소여야 합니다", Toast.LENGTH_LONG).show();
            }
        });
        root.addView(save);

        Button refresh = new Button(this);
        refresh.setText("지금 새로고침");
        refresh.setOnClickListener(v -> refreshNow());
        root.addView(refresh);

        Button open = new Button(this);
        open.setText("통합 현황판 열기");
        open.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Updater.DASHBOARD))));
        root.addView(open);

        setContentView(root);
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) { super.onNewIntent(i); handle(i); }

    private void handle(Intent i) {
        Uri d = i == null ? null : i.getData();
        if (d != null && "khbswidget".equals(d.getScheme())) {
            String u = d.getQueryParameter("u");
            if (u != null && u.startsWith("https://script.google.com/")) {
                Store.setUrl(this, u);
                Toast.makeText(this, "설정을 저장했습니다", Toast.LENGTH_SHORT).show();
                refreshNow();
                return;
            }
            Toast.makeText(this, "설정 링크가 올바르지 않습니다", Toast.LENGTH_LONG).show();
        }
        show();
    }

    private void refreshNow() {
        status.setText("읽는 중…");
        new Thread(() -> {
            Updater.fetch(this);
            Updater.renderAll(this, false);
            runOnUiThread(this::show);
        }).start();
    }

    private void show() {
        StringBuilder s = new StringBuilder();
        if (Store.url(this).isEmpty()) {
            s.append("아직 설정 전입니다.\n채팅에 있는 설정 링크를 이 태블릿에서 한 번 눌러 주세요.");
        } else {
            s.append("설정 완료\n");
            String err = Store.lastError(this);
            s.append(err.isEmpty() ? "마지막으로 받은 시각이 위젯 오른쪽 위에 나옵니다." : "마지막 연결 오류: " + err);
            s.append("\n\n홈 화면 빈 곳을 길게 누르고 → 위젯 → 「KHBS 위젯」을 끌어다 놓으면 됩니다.");
        }
        status.setText(s);
    }
}
