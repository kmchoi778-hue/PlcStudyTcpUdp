package com.plcstudy.tcpudp;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.util.Locale;

/** 송수신 데이터 변환 (HEX / 문자열 / 종단문자) */
public final class Codec {
    private Codec() {}

    public static Charset charset(String name) {
        try {
            return Charset.forName(name);
        } catch (Exception e) {
            return Charset.forName("UTF-8");
        }
    }

    public static byte[] termBytes(String term) {
        switch (term) {
            case "CR": return new byte[]{0x0D};
            case "LF": return new byte[]{0x0A};
            case "CRLF": return new byte[]{0x0D, 0x0A};
            default: return new byte[0];
        }
    }

    /** 입력 문자열을 송신 바이트로 변환. HEX 형식 오류면 IllegalArgumentException */
    public static byte[] encode(String input, boolean hex, String term, String charsetName) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] body = hex ? parseHex(input) : parseText(input, charsetName);
        out.write(body, 0, body.length);
        byte[] t = termBytes(term);
        out.write(t, 0, t.length);
        return out.toByteArray();
    }

    /** "01 03 0A", "01030A", "0x01,0x03" 모두 허용 */
    public static byte[] parseHex(String s) {
        String clean = s.replace("0x", "").replace("0X", "")
                .replaceAll("[\\s,:;\\-]", "");
        if (clean.length() % 2 != 0) {
            throw new IllegalArgumentException("HEX 자릿수가 홀수입니다 (2자리씩 입력)");
        }
        byte[] r = new byte[clean.length() / 2];
        for (int i = 0; i < r.length; i++) {
            int hi = Character.digit(clean.charAt(i * 2), 16);
            int lo = Character.digit(clean.charAt(i * 2 + 1), 16);
            if (hi < 0 || lo < 0) {
                throw new IllegalArgumentException("HEX가 아닌 문자가 있습니다: " + clean.substring(i * 2, i * 2 + 2));
            }
            r[i] = (byte) ((hi << 4) | lo);
        }
        return r;
    }

    /** 문자열 송신: <CR> <LF> <STX> <ETX> 와 \r \n \t 이스케이프 지원 */
    public static byte[] parseText(String s, String charsetName) {
        String t = s.replace("<CR>", "\r").replace("<LF>", "\n")
                .replace("<STX>", "\u0002").replace("<ETX>", "\u0003")
                .replace("<ENQ>", "\u0005").replace("<ACK>", "\u0006")
                .replace("<NAK>", "\u0015")
                .replace("\\r", "\r").replace("\\n", "\n").replace("\\t", "\t");
        return t.getBytes(charset(charsetName));
    }

    public static String toHex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 3);
        for (int i = 0; i < b.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(String.format(Locale.US, "%02X", b[i] & 0xFF));
        }
        return sb.toString();
    }

    /** 수신 바이트를 읽기 쉬운 문자열로 (제어문자는 <CR> 형태로 표시) */
    public static String toText(byte[] b, String charsetName) {
        String s = new String(b, charset(charsetName));
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\r') sb.append("<CR>");
            else if (c == '\n') sb.append("<LF>");
            else if (c == '\t') sb.append("<TAB>");
            else if (c == 0x02) sb.append("<STX>");
            else if (c == 0x03) sb.append("<ETX>");
            else if (c == 0x05) sb.append("<ENQ>");
            else if (c == 0x06) sb.append("<ACK>");
            else if (c == 0x15) sb.append("<NAK>");
            else if (c < 0x20 || c == 0x7F) sb.append(String.format(Locale.US, "<%02X>", (int) c));
            else sb.append(c);
        }
        return sb.toString();
    }

    public static String formatBytes(long n) {
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return String.format(Locale.US, "%.1f KB", n / 1024.0);
        return String.format(Locale.US, "%.2f MB", n / (1024.0 * 1024.0));
    }

    public static boolean isValidIp(String ip) {
        String[] p = ip.trim().split("\\.", -1);
        if (p.length != 4) return false;
        for (String x : p) {
            if (x.isEmpty() || x.length() > 3) return false;
            try {
                int v = Integer.parseInt(x);
                if (v < 0 || v > 255) return false;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return true;
    }

    /** 1~65535 이면 포트값, 아니면 -1 */
    public static int parsePort(String s) {
        try {
            int v = Integer.parseInt(s.trim());
            return (v >= 1 && v <= 65535) ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
