package com.plcstudy.tcpudp;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 송수신 로그 표시 */
public class LogAdapter extends BaseAdapter {
    private final List<LogEntry> items;
    private final LayoutInflater inflater;
    private final int cTx, cRx, cSys, cErr, cText;

    boolean showTime = true, showDate = false, showIp = true, showMark = true;

    private final SimpleDateFormat fmtTime = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);
    private final SimpleDateFormat fmtDateTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US);

    public LogAdapter(Context c, List<LogEntry> items) {
        this.items = items;
        this.inflater = LayoutInflater.from(c);
        cTx = c.getColor(R.color.tx);
        cRx = c.getColor(R.color.rx);
        cSys = c.getColor(R.color.sys);
        cErr = c.getColor(R.color.err);
        cText = c.getColor(R.color.text);
    }

    @Override public int getCount() { return items.size(); }
    @Override public Object getItem(int i) { return items.get(i); }
    @Override public long getItemId(int i) { return i; }

    int colorOf(int type) {
        switch (type) {
            case LogEntry.TX: return cTx;
            case LogEntry.RX: return cRx;
            case LogEntry.ERR: return cErr;
            default: return cSys;
        }
    }

    String meta(LogEntry e) {
        StringBuilder sb = new StringBuilder();
        if (showDate) sb.append(fmtDateTime.format(new Date(e.time)));
        else if (showTime) sb.append(fmtTime.format(new Date(e.time)));
        if (e.proto != null) {
            if (sb.length() > 0) sb.append("  ");
            sb.append(e.proto);
        }
        if (showIp && e.peer != null) {
            if (sb.length() > 0) sb.append("  ");
            sb.append(e.type == LogEntry.TX ? "→ " : (e.type == LogEntry.RX ? "← " : "")).append(e.peer);
        }
        return sb.toString();
    }

    /** 파일 저장용 한 줄 */
    String toLine(LogEntry e) {
        StringBuilder sb = new StringBuilder();
        sb.append('[').append(fmtDateTime.format(new Date(e.time))).append("] ");
        sb.append(String.format(Locale.US, "%-3s ", e.mark()));
        if (e.proto != null) sb.append(e.proto).append(' ');
        if (e.peer != null) sb.append(e.peer).append(' ');
        sb.append(": ").append(e.text);
        return sb.toString();
    }

    static class Holder {
        TextView badge, meta, data;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_log, parent, false);
            h = new Holder();
            h.badge = convertView.findViewById(R.id.tvBadge);
            h.meta = convertView.findViewById(R.id.tvMeta);
            h.data = convertView.findViewById(R.id.tvData);
            convertView.setTag(h);
        } else {
            h = (Holder) convertView.getTag();
        }
        LogEntry e = items.get(position);
        int color = colorOf(e.type);

        h.badge.setVisibility(showMark ? View.VISIBLE : View.GONE);
        h.badge.setText(e.mark());
        h.badge.setBackgroundTintList(ColorStateList.valueOf(color));

        String m = meta(e);
        h.meta.setVisibility(m.isEmpty() ? View.GONE : View.VISIBLE);
        h.meta.setText(m);

        h.data.setText(e.text);
        h.data.setTextColor(e.type == LogEntry.SYS ? cSys : (e.type == LogEntry.ERR ? cErr : cText));
        return convertView;
    }
}
