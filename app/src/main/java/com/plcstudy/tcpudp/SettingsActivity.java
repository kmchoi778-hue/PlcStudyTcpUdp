package com.plcstudy.tcpudp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** 설정 화면 */
public class SettingsActivity extends Activity {

    private LinearLayout container;
    private SharedPreferences sp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        Ui.setupTopBar(this, "설정");
        container = findViewById(R.id.container);
        sp = Prefs.get(this);
        build();
    }

    private void build() {
        container.removeAllViews();

        container.addView(Ui.label(this, "송수신 데이터"));
        LinearLayout p1 = Ui.panel(this);
        addSwitch(p1, "HEX 모드", "데이터를 16진수로 송신·표시", Prefs.HEX, false);
        addChoice(p1, "송신 종단문자", "보낼 때 끝에 자동으로 붙임", Prefs.TERM,
                new String[]{"NONE", "CR", "LF", "CRLF"},
                new String[]{"없음", "CR (0x0D)", "LF (0x0A)", "CR+LF"}, "NONE");
        addChoice(p1, "문자 코드", "문자열 송수신 인코딩", Prefs.CHARSET,
                new String[]{"UTF-8", "EUC-KR", "US-ASCII"},
                new String[]{"UTF-8", "EUC-KR (한글 완성형)", "ASCII"}, "UTF-8");
        addSwitch(p1, "송신 후 입력 지우기", "보내기를 누르면 입력칸을 비움", Prefs.CLEAR_ON_SEND, false);
        addNumber(p1, "반복 송신 간격", "반복 켜기 시 기본 간격", Prefs.REPEAT_MS, 1000, 10, 600000, "ms");
        addNumber(p1, "TCP 서버 최대 접속 수", "동시에 받을 클라이언트 수", Prefs.MAX_CLIENTS, 5, 1, 20, "대");
        container.addView(p1);

        container.addView(Ui.label(this, "로그 표시"));
        LinearLayout p2 = Ui.panel(this);
        addSwitch(p2, "보낸 데이터 표시", "송신(TX) 내용도 로그에 표시", Prefs.LOCAL_ECHO, true);
        addSwitch(p2, "시간 표시", "시:분:초.밀리초", Prefs.SHOW_TIME, true);
        addSwitch(p2, "날짜 표시", "년-월-일 함께 표시", Prefs.SHOW_DATE, false);
        addSwitch(p2, "상대 IP 표시", "송수신 상대 주소 표시", Prefs.SHOW_IP, true);
        addSwitch(p2, "TX / RX 표시", "송수신 구분 배지 표시", Prefs.SHOW_MARK, true);
        addNumber(p2, "로그 최대 줄 수", "넘으면 오래된 줄부터 삭제", Prefs.MAX_LINES, 500, 50, 5000, "줄");
        container.addView(p2);

        container.addView(Ui.label(this, "기타"));
        LinearLayout p3 = Ui.panel(this);
        addSwitch(p3, "통신 중 화면 켜짐 유지", "연결되어 있는 동안 화면이 꺼지지 않음", Prefs.KEEP_SCREEN, true);
        container.addView(p3);

        TextView foot = new TextView(this);
        foot.setText("PLC STUDY TCP/UDP 테스트 툴 v1.0\n" + getString(R.string.copyright));
        foot.setTextColor(getColor(R.color.text3));
        foot.setTextSize(11);
        foot.setGravity(Gravity.CENTER);
        foot.setLineSpacing(0, 1.3f);
        foot.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 8));
        container.addView(foot);
    }

    private LinearLayout row(LinearLayout panel, String title, String desc) {
        if (panel.getChildCount() > 0) panel.addView(Ui.divider(this));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int ph = Ui.dp(this, 16), pv = Ui.dp(this, 12);
        row.setPadding(ph, pv, ph, pv);
        row.setBackgroundResource(R.drawable.bg_row);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(getColor(R.color.text));
        t.setTextSize(15);
        texts.addView(t);
        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextColor(getColor(R.color.text2));
        d.setTextSize(12);
        texts.addView(d);
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        panel.addView(row);
        return row;
    }

    private void addSwitch(LinearLayout panel, String title, String desc, String key, boolean def) {
        LinearLayout r = row(panel, title, desc);
        Switch sw = new Switch(this);
        sw.setChecked(sp.getBoolean(key, def));
        int[][] states = {new int[]{android.R.attr.state_checked}, new int[]{}};
        sw.setThumbTintList(new ColorStateList(states, new int[]{getColor(R.color.accent), getColor(R.color.text2)}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{0x6622D3EE, getColor(R.color.stroke)}));
        sw.setOnCheckedChangeListener((b, c) -> sp.edit().putBoolean(key, c).apply());
        r.addView(sw);
        r.setOnClickListener(v -> sw.toggle());
    }

    private void addChoice(LinearLayout panel, String title, String desc, String key,
                           String[] keys, String[] labels, String def) {
        LinearLayout r = row(panel, title, desc);
        TextView val = valueView();
        r.addView(val);
        Runnable show = () -> {
            String cur = sp.getString(key, def);
            String label = cur;
            for (int i = 0; i < keys.length; i++) if (keys[i].equals(cur)) label = labels[i];
            val.setText(label);
        };
        show.run();
        r.setOnClickListener(v -> {
            String cur = sp.getString(key, def);
            int sel = 0;
            for (int i = 0; i < keys.length; i++) if (keys[i].equals(cur)) sel = i;
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setSingleChoiceItems(labels, sel, (d, which) -> {
                        sp.edit().putString(key, keys[which]).apply();
                        show.run();
                        d.dismiss();
                    })
                    .show();
        });
    }

    private void addNumber(LinearLayout panel, String title, String desc, String key,
                           int def, int min, int max, String unit) {
        LinearLayout r = row(panel, title, desc);
        TextView val = valueView();
        r.addView(val);
        val.setText(sp.getInt(key, def) + " " + unit);
        r.setOnClickListener(v -> {
            EditText et = new EditText(this);
            et.setInputType(InputType.TYPE_CLASS_NUMBER);
            et.setText(String.valueOf(sp.getInt(key, def)));
            et.setSelectAllOnFocus(true);
            LinearLayout box = new LinearLayout(this);
            int pad = Ui.dp(this, 20);
            box.setPadding(pad, Ui.dp(this, 8), pad, 0);
            box.addView(et, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            new AlertDialog.Builder(this)
                    .setTitle(title + " (" + min + " ~ " + max + " " + unit + ")")
                    .setView(box)
                    .setPositiveButton("확인", (d, w) -> {
                        try {
                            int n = Integer.parseInt(et.getText().toString().trim());
                            n = Math.max(min, Math.min(max, n));
                            sp.edit().putInt(key, n).apply();
                            val.setText(n + " " + unit);
                        } catch (NumberFormatException e) {
                            Ui.toast(this, "숫자를 입력하세요");
                        }
                    })
                    .setNegativeButton("취소", null)
                    .show();
        });
    }

    private TextView valueView() {
        TextView val = new TextView(this);
        val.setTextColor(getColor(R.color.accent));
        val.setTextSize(13);
        val.setPadding(Ui.dp(this, 12), 0, 0, 0);
        return val;
    }
}
