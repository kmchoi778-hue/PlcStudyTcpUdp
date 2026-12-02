package com.plcstudy.tcpudp;

import android.content.Context;
import android.content.SharedPreferences;

/** 앱 설정 저장 (SharedPreferences) */
public final class Prefs {
    private Prefs() {}

    public static final String NAME = "plcstudy_prefs";

    public static final String HEX = "hex";
    public static final String TERM = "term";              // NONE, CR, LF, CRLF
    public static final String CHARSET = "charset";        // UTF-8, EUC-KR, US-ASCII
    public static final String SHOW_TIME = "show_time";
    public static final String SHOW_DATE = "show_date";
    public static final String SHOW_IP = "show_ip";
    public static final String SHOW_MARK = "show_mark";
    public static final String LOCAL_ECHO = "local_echo";
    public static final String CLEAR_ON_SEND = "clear_on_send";
    public static final String REPEAT_MS = "repeat_ms";
    public static final String MAX_LINES = "max_lines";
    public static final String KEEP_SCREEN = "keep_screen";
    public static final String MAX_CLIENTS = "max_clients";

    public static SharedPreferences get(Context c) {
        return c.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static boolean hex(Context c) { return get(c).getBoolean(HEX, false); }
    public static String term(Context c) { return get(c).getString(TERM, "NONE"); }
    public static String charset(Context c) { return get(c).getString(CHARSET, "UTF-8"); }
    public static boolean showTime(Context c) { return get(c).getBoolean(SHOW_TIME, true); }
    public static boolean showDate(Context c) { return get(c).getBoolean(SHOW_DATE, false); }
    public static boolean showIp(Context c) { return get(c).getBoolean(SHOW_IP, true); }
    public static boolean showMark(Context c) { return get(c).getBoolean(SHOW_MARK, true); }
    public static boolean localEcho(Context c) { return get(c).getBoolean(LOCAL_ECHO, true); }
    public static boolean clearOnSend(Context c) { return get(c).getBoolean(CLEAR_ON_SEND, false); }
    public static boolean keepScreen(Context c) { return get(c).getBoolean(KEEP_SCREEN, true); }
    public static int repeatMs(Context c) { return get(c).getInt(REPEAT_MS, 1000); }
    public static int maxLines(Context c) { return get(c).getInt(MAX_LINES, 500); }
    public static int maxClients(Context c) { return get(c).getInt(MAX_CLIENTS, 5); }

    public static String termLabel(String term) {
        switch (term) {
            case "CR": return "CR";
            case "LF": return "LF";
            case "CRLF": return "CR+LF";
            default: return "없음";
        }
    }
}
