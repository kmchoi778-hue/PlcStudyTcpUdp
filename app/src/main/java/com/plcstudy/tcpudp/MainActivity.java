package com.plcstudy.tcpudp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 첫 화면: 기능 선택 */
public class MainActivity extends Activity {

    private TextView tvNet;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        tvNet = findViewById(R.id.tvNet);

        LinearLayout gridComm = findViewById(R.id.gridComm);
        addRow(gridComm,
                card(R.drawable.ic_tcp_client, "TCP 클라이언트", "서버에 접속해\n데이터 송수신", v -> openComm(CommActivity.M_CLIENT)),
                card(R.drawable.ic_tcp_server, "TCP 서버", "클라이언트 최대 5대\n동시 접속", v -> openComm(CommActivity.M_SERVER)));
        addRow(gridComm,
                card(R.drawable.ic_udp, "UDP", "데이터그램 송수신\n브로드캐스트 지원", v -> openComm(CommActivity.M_UDP)),
                card(R.drawable.ic_combo, "TCP 서버 + UDP", "두 프로토콜\n동시 테스트", v -> openComm(CommActivity.M_COMBO)));

        LinearLayout gridTools = findViewById(R.id.gridTools);
        addRow(gridTools,
                card(R.drawable.ic_ping, "PING", "상대 장비\n응답 확인", v -> startActivity(new Intent(this, PingActivity.class))),
                card(R.drawable.ic_netinfo, "네트워크 정보", "내 IP · 게이트웨이\n서브넷 마스크", v -> startActivity(new Intent(this, NetInfoActivity.class))));

        findViewById(R.id.rowSettings).setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.header).setOnClickListener(v -> showAbout());
        findViewById(R.id.footer).setOnClickListener(v -> openYoutube());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshNet();
    }

    private void refreshNet() {
        String type = "연결 없음";
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            Network n = cm == null ? null : cm.getActiveNetwork();
            NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
            if (nc != null) {
                if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) type = "Wi-Fi";
                else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) type = "Ethernet";
                else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) type = "모바일 데이터";
                else type = "네트워크";
            }
        } catch (Exception ignored) {
        }
        String ip = NetUtil.localIp();
        tvNet.setText("● " + type + "  " + (ip == null ? "IP 없음" : ip));
    }

    private void openComm(String mode) {
        Intent i = new Intent(this, CommActivity.class);
        i.putExtra(CommActivity.EXTRA_MODE, mode);
        startActivity(i);
    }

    private View card(int icon, String name, String desc, View.OnClickListener l) {
        View v = LayoutInflater.from(this).inflate(R.layout.item_tool, null, false);
        ((ImageView) v.findViewById(R.id.ivIcon)).setImageResource(icon);
        ((TextView) v.findViewById(R.id.tvName)).setText(name);
        ((TextView) v.findViewById(R.id.tvDesc)).setText(desc);
        v.setOnClickListener(l);
        return v;
    }

    private void addRow(LinearLayout parent, View a, View b) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int m = Ui.dp(this, 5);
        for (View v : new View[]{a, b}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(m, m, m, m);
            row.addView(v, lp);
        }
        parent.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void openYoutube() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/@plcstudy")));
        } catch (Exception e) {
            Ui.toast(this, "브라우저를 열 수 없습니다");
        }
    }

    private void showAbout() {
        String ver = "1.0";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        new AlertDialog.Builder(this)
                .setIcon(R.mipmap.ic_launcher)
                .setTitle("PLC STUDY TCP/UDP 테스트 툴")
                .setMessage("버전 " + ver + "\n\n"
                        + "PLC·HMI·로봇 등 이더넷 장비와의 TCP/UDP 통신을 점검하는 교육·실습용 도구입니다.\n\n"
                        + "• TCP 클라이언트 / TCP 서버(최대 5대)\n"
                        + "• UDP (브로드캐스트) / TCP 서버 + UDP 동시\n"
                        + "• HEX 송수신, 종단문자, 반복 송신, 빠른 전송\n"
                        + "• PING, 네트워크 정보, 로그 저장·공유\n\n"
                        + "© 2026 PLC STUDY. All rights reserved.\n"
                        + "youtube.com/@plcstudy")
                .setPositiveButton("확인", null)
                .setNeutralButton("유튜브 채널", (d, w) -> openYoutube())
                .show();
    }
}
