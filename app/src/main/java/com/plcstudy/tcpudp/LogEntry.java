package com.plcstudy.tcpudp;

/** 로그 한 줄 */
public class LogEntry {
    public static final int TX = 0;
    public static final int RX = 1;
    public static final int SYS = 2;
    public static final int ERR = 3;

    public final int type;
    public final long time;
    public final String peer;   // 상대 주소 (없으면 null)
    public final String proto;  // TCP / UDP (없으면 null)
    public final String text;

    public LogEntry(int type, String proto, String peer, String text) {
        this.type = type;
        this.time = System.currentTimeMillis();
        this.proto = proto;
        this.peer = peer;
        this.text = text;
    }

    public String mark() {
        switch (type) {
            case TX: return "TX";
            case RX: return "RX";
            case ERR: return "ERR";
            default: return "SYS";
        }
    }
}
