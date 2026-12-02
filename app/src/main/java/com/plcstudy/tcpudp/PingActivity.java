package com.plcstudy.tcpudp;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** PING 테스트 (시스템 ping 명령 사용) */
public class PingActivity extends Activity {

    private EditText etIp, etCount, etSize;
    private Button btnPing;
    private TextView tvOut, tvReply, tvAvg, tvLoss;
    private ScrollView svOut;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile Process process;
    private volatile boolean running;

    private int sent, replies;
    private double sumMs;
    private final SpannableStringBuilder out = new SpannableStringBuilder();

    private static final Pattern TIME = Pattern.compile("time[=<]([0-9.]+)\\s*ms");
    private static final Pattern SEQ = Pattern.compile("icmp_seq=(\\d+)");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ping);
        Ui.setupTopBar(this, "PING");

        etIp = findViewById(R.id.etIp);
        etCount = findViewById(R.id.etCount);
        etSize = findViewById(R.id.etSize);
        btnPing = findViewById(R.id.btnPing);
        tvOut = findViewById(R.id.tvOut);
        svOut = findViewById(R.id.svOut);
        tvReply = findViewById(R.id.tvStatReply);
        tvAvg = findViewById(R.id.tvStatAvg);
        tvLoss = findViewById(R.id.tvStatLoss);

        SharedPreferences sp = Prefs.get(this);
        etIp.setText(sp.getString("ping_ip", "192.168.0.10"));
        etCount.setText(sp.getString("ping_count", "4"));
        etSize.setText(sp.getString("ping_size", "56"));

        btnPing.setOnClickListener(v -> {
            if (running) stopPing();
            else startPing();
        });
        resetStats();
        updateButton();
        tvOut.setText("대상 IP를 입력하고 [PING 시작]을 누르세요.");
        tvOut.setTextColor(getColor(R.color.text3));
    }

    @Override
    protected void onDestroy() {
        stopPing();
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void updateButton() {
        btnPing.setText(running ? "중지" : "PING 시작");
        btnPing.setBackgroundResource(running ? R.drawable.bg_btn_danger : R.drawable.bg_btn_primary);
        btnPing.setTextColor(getColor(running ? R.color.err : R.color.on_accent));
        etIp.setEnabled(!running);
        etCount.setEnabled(!running);
        etSize.setEnabled(!running);
    }

    private void resetStats() {
        sent = 0;
        replies = 0;
        sumMs = 0;
        updateStats();
    }

    private void updateStats() {
        tvReply.setText("응답\n" + replies + " / " + sent);
        tvAvg.setText("평균\n" + (replies == 0 ? "-" : String.format(Locale.US, "%.1f ms", sumMs / replies)));
        int loss = sent == 0 ? 0 : (int) Math.round((sent - replies) * 100.0 / sent);
        tvLoss.setText("손실\n" + (sent == 0 ? "-" : loss + " %"));
        tvLoss.setTextColor(getColor(sent > 0 && loss > 0 ? R.color.err : R.color.text));
    }

    private void append(String line, int colorRes) {
        int start = out.length();
        out.append(line).append('\n');
        out.setSpan(new ForegroundColorSpan(getColor(colorRes)), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tvOut.setText(out);
        svOut.post(() -> svOut.fullScroll(ScrollView.FOCUS_DOWN));
    }

    private void startPing() {
        String ip = etIp.getText().toString().trim();
        if (!Codec.isValidIp(ip)) {
            Ui.toast(this, "IP 주소 형식이 올바르지 않습니다");
            return;
        }
        int count, size;
        try {
            count = Math.max(1, Math.min(9999, Integer.parseInt(etCount.getText().toString().trim())));
            size = Math.max(0, Math.min(65507, Integer.parseInt(etSize.getText().toString().trim())));
        } catch (NumberFormatException e) {
            Ui.toast(this, "횟수와 크기를 숫자로 입력하세요");
            return;
        }
        Prefs.get(this).edit()
                .putString("ping_ip", ip)
                .putString("ping_count", String.valueOf(count))
                .putString("ping_size", String.valueOf(size))
                .apply();
        Ui.hideKeyboard(this);

        out.clear();
        tvOut.setTextColor(getColor(R.color.text));
        resetStats();
        running = true;
        updateButton();
        append("PING " + ip + "  (" + size + " bytes × " + count + "회)", R.color.accent);

        final int fCount = count, fSize = size;
        new Thread(() -> {
            try {
                ProcessBuilder pb = new ProcessBuilder("/system/bin/ping", "-c", String.valueOf(fCount),
                        "-s", String.valueOf(fSize), "-W", "2", ip);
                pb.redirectErrorStream(true);
                process = pb.start();
                BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream()));
                String line;
                while ((line = br.readLine()) != null) {
                    final String l = line;
                    ui.post(() -> onLine(l));
                }
                process.waitFor();
            } catch (Exception e) {
                final String msg = e.getMessage();
                ui.post(() -> append("오류: " + msg, R.color.err));
            } finally {
                ui.post(() -> {
                    if (running) {
                        running = false;
                        updateStats();
                        append("완료", R.color.text3);
                        updateButton();
                    }
                });
            }
        }, "ping").start();
    }

    private void onLine(String line) {
        if (line.trim().isEmpty() || line.startsWith("PING ")) return;
        Matcher t = TIME.matcher(line);
        Matcher s = SEQ.matcher(line);
        if (t.find()) {
            replies++;
            sumMs += Double.parseDouble(t.group(1));
            if (s.find()) sent = Math.max(sent, Integer.parseInt(s.group(1)));
            else sent++;
            if (sent < replies) sent = replies;
            updateStats();
            append(line, R.color.rx);
        } else if (line.contains("packets transmitted")) {
            Matcher m = Pattern.compile("(\\d+) packets transmitted, (\\d+) received").matcher(line);
            if (m.find()) {
                sent = Integer.parseInt(m.group(1));
                replies = Math.min(replies, Integer.parseInt(m.group(2)));
                updateStats();
            }
            append(line, R.color.text2);
        } else if (line.contains("Unreachable") || line.contains("unknown") || line.contains("100% packet loss")) {
            append(line, R.color.err);
        } else {
            append(line, R.color.text2);
        }
    }

    private void stopPing() {
        Process p = process;
        if (running && p != null) {
            p.destroy();
            append("사용자가 중지했습니다", R.color.tx);
        }
        running = false;
        if (btnPing != null) updateButton();
    }
}
