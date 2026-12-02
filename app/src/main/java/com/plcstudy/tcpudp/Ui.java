package com.plcstudy.tcpudp;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** 화면 공통 도우미 */
public final class Ui {
    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    }

    public static void hideKeyboard(Activity a) {
        View v = a.getCurrentFocus();
        if (v == null) return;
        InputMethodManager imm = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        v.clearFocus();
    }

    /** 상단바 제목 + 뒤로가기 */
    public static void setupTopBar(Activity a, String title) {
        TextView t = a.findViewById(R.id.tvTitle);
        t.setText(title);
        ImageButton back = a.findViewById(R.id.btnBack);
        back.setOnClickListener(v -> a.onBackPressed());
    }

    /** 칩(토글 버튼) 생성 */
    public static TextView chip(Context c, String text, boolean selected, View.OnClickListener l) {
        TextView tv = new TextView(c, null, 0, R.style.Chip);
        tv.setText(text);
        tv.setSelected(selected);
        tv.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(c, 32));
        lp.setMarginEnd(dp(c, 6));
        tv.setLayoutParams(lp);
        return tv;
    }

    /** 섹션 제목 */
    public static TextView label(Context c, String text) {
        TextView tv = new TextView(c, null, 0, R.style.Label);
        tv.setText(text);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(c, 6), dp(c, 18), 0, dp(c, 6));
        tv.setLayoutParams(lp);
        return tv;
    }

    /** 패널(카드) 컨테이너 */
    public static LinearLayout panel(Context c) {
        LinearLayout p = new LinearLayout(c);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackgroundResource(R.drawable.bg_panel);
        p.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return p;
    }

    /** 패널 안 구분선 */
    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(c.getColor(R.color.stroke));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1);
        lp.setMarginStart(dp(c, 16));
        v.setLayoutParams(lp);
        return v;
    }
}
