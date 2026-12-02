package com.plcstudy.tcpudp;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 내 IP 주소 조회 */
public final class NetUtil {
    private NetUtil() {}

    /** [인터페이스명, IPv4, prefix] 목록 */
    public static List<String[]> ipv4List() {
        List<String[]> r = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (java.net.InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    InetAddress a = ia.getAddress();
                    if (a instanceof Inet4Address) {
                        r.add(new String[]{ni.getName(), a.getHostAddress(), String.valueOf(ia.getNetworkPrefixLength())});
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return r;
    }

    /** 대표 IPv4 (Wi-Fi 우선) — 없으면 null */
    public static String localIp() {
        List<String[]> list = ipv4List();
        for (String[] x : list) if (x[0].startsWith("wlan")) return x[1];
        for (String[] x : list) if (x[0].startsWith("eth")) return x[1];
        for (String[] x : list) if (!x[0].startsWith("rmnet") && !x[0].startsWith("dummy")) return x[1];
        return list.isEmpty() ? null : list.get(0)[1];
    }

    public static String prefixToMask(int prefix) {
        if (prefix < 0 || prefix > 32) return "-";
        long mask = prefix == 0 ? 0 : (0xFFFFFFFFL << (32 - prefix)) & 0xFFFFFFFFL;
        return ((mask >> 24) & 0xFF) + "." + ((mask >> 16) & 0xFF) + "." + ((mask >> 8) & 0xFF) + "." + (mask & 0xFF);
    }
}
