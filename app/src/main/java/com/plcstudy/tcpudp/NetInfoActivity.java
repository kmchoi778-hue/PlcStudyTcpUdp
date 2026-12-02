package com.plcstudy.tcpudp;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.List;

/** 내 네트워크 정보 (IP, 서브넷, 게이트웨이, DNS, SSID) */
public class NetInfoActivity extends Activity {

    private static final int REQ_LOC = 7;
    private LinearLayout container;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        Ui.setupTopBar(this, "네트워크 정보");
        container = findViewById(R.id.container);
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQ_LOC);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOC) refresh();
    }

    @SuppressWarnings("deprecation")
    private void refresh() {
        container.removeAllViews();

        String type = "연결 없음", iface = "-", ip = "-", mask = "-", gateway = "-", dns = "-";
        boolean wifi = false;
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            Network n = cm == null ? null : cm.getActiveNetwork();
            if (n != null) {
                NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                if (nc != null) {
                    if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) { type = "Wi-Fi"; wifi = true; }
                    else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) type = "Ethernet";
                    else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) type = "모바일 데이터";
                    else type = "기타";
                }
                LinkProperties lp = cm.getLinkProperties(n);
                if (lp != null) {
                    if (lp.getInterfaceName() != null) iface = lp.getInterfaceName();
                    for (LinkAddress la : lp.getLinkAddresses()) {
                        if (la.getAddress() instanceof Inet4Address) {
                            ip = la.getAddress().getHostAddress();
                            mask = NetUtil.prefixToMask(la.getPrefixLength()) + "  (/" + la.getPrefixLength() + ")";
                            break;
                        }
                    }
                    for (RouteInfo r : lp.getRoutes()) {
                        if (r.isDefaultRoute() && r.getGateway() instanceof Inet4Address) {
                            gateway = r.getGateway().getHostAddress();
                            break;
                        }
                    }
                    StringBuilder sb = new StringBuilder();
                    for (InetAddress a : lp.getDnsServers()) {
                        if (sb.length() > 0) sb.append("\n");
                        sb.append(a.getHostAddress());
                    }
                    if (sb.length() > 0) dns = sb.toString();
                }
            }
        } catch (Exception ignored) {
        }

        container.addView(Ui.label(this, "현재 네트워크"));
        LinearLayout p1 = Ui.panel(this);
        addRow(p1, "연결 방식", type, false);
        addRow(p1, "IP 주소", ip, true);
        addRow(p1, "서브넷 마스크", mask, true);
        addRow(p1, "게이트웨이", gateway, true);
        addRow(p1, "DNS", dns, true);
        addRow(p1, "인터페이스", iface, false);
        container.addView(p1);

        if (wifi) {
            container.addView(Ui.label(this, "Wi-Fi"));
            LinearLayout p2 = Ui.panel(this);
            String ssid = "-", speed = "-", rssi = "-";
            try {
                WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                WifiInfo wi = wm == null ? null : wm.getConnectionInfo();
                if (wi != null) {
                    ssid = wi.getSSID();
                    if (ssid == null || ssid.contains("unknown ssid")) {
                        ssid = "확인 불가 (위치 권한·위치 켜기 필요)";
                    } else {
                        ssid = ssid.replace("\"", "");
                    }
                    speed = wi.getLinkSpeed() + " Mbps";
                    int r = wi.getRssi();
                    rssi = r + " dBm  " + (r >= -55 ? "(매우 좋음)" : r >= -67 ? "(좋음)" : r >= -75 ? "(보통)" : "(약함)");
                }
            } catch (Exception ignored) {
            }
            addRow(p2, "SSID", ssid, true);
            addRow(p2, "링크 속도", speed, false);
            addRow(p2, "신호 세기", rssi, false);
            container.addView(p2);
        }

        container.addView(Ui.label(this, "모든 IPv4 인터페이스"));
        LinearLayout p3 = Ui.panel(this);
        List<String[]> list = NetUtil.ipv4List();
        if (list.isEmpty()) {
            addRow(p3, "-", "없음", false);
        } else {
            for (String[] x : list) addRow(p3, x[0], x[1] + " /" + x[2], true);
        }
        container.addView(p3);

        TextView refresh = new TextView(this);
        refresh.setText("새로고침");
        refresh.setGravity(Gravity.CENTER);
        refresh.setTextColor(getColor(R.color.accent));
        refresh.setTextSize(14);
        refresh.setBackgroundResource(R.drawable.bg_btn_ghost);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
        lp.topMargin = Ui.dp(this, 18);
        refresh.setLayoutParams(lp);
        refresh.setOnClickListener(v -> refresh());
        container.addView(refresh);

        TextView tip = new TextView(this);
        tip.setText("값을 누르면 클립보드에 복사됩니다.");
        tip.setTextColor(getColor(R.color.text3));
        tip.setTextSize(12);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, Ui.dp(this, 10), 0, 0);
        container.addView(tip);
    }

    private void addRow(LinearLayout panel, String label, String value, boolean copyable) {
        if (panel.getChildCount() > 0) panel.addView(Ui.divider(this));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int ph = Ui.dp(this, 16), pv = Ui.dp(this, 13);
        row.setPadding(ph, pv, ph, pv);

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(getColor(R.color.text2));
        l.setTextSize(13);
        row.addView(l, new LinearLayout.LayoutParams(Ui.dp(this, 110), LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(getColor(R.color.text));
        v.setTextSize(14);
        v.setTypeface(android.graphics.Typeface.MONOSPACE);
        v.setGravity(Gravity.END);
        row.addView(v, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        if (copyable && !"-".equals(value)) {
            row.setBackgroundResource(R.drawable.bg_row);
            row.setOnClickListener(x -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) {
                    String copy = value.split("[\\s/]")[0];
                    cm.setPrimaryClip(ClipData.newPlainText(label, copy));
                    Ui.toast(this, label + " 복사: " + copy);
                }
            });
        }
        panel.addView(row);
    }
}
