package com.plcstudy.tcpudp;

import java.io.Closeable;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 통신 채널 공통 (TCP 클라이언트 / TCP 서버 / UDP) */
public abstract class Channel {

    public static final int IDLE = 0;
    public static final int CONNECTING = 1;
    public static final int ACTIVE = 2;

    /** 콜백은 백그라운드 스레드에서 호출됨 */
    public interface Listener {
        void onState(Channel ch, int state, String info);
        void onData(Channel ch, String peer, byte[] data);
        void onSent(Channel ch, String peer, byte[] data);
        void onPeers(Channel ch, List<String> peers);
        void onMessage(Channel ch, boolean error, String msg);
    }

    protected final Listener listener;
    protected final ExecutorService sender = Executors.newSingleThreadExecutor();
    protected volatile boolean running;
    protected volatile int state = IDLE;

    protected Channel(Listener l) {
        this.listener = l;
    }

    public abstract String proto();
    public abstract void start();
    public abstract void stop();
    public abstract void send(byte[] data);

    public int getState() { return state; }
    public boolean isRunning() { return running; }

    protected void setState(int s, String info) {
        state = s;
        listener.onState(this, s, info);
    }

    public void dispose() {
        stop();
        sender.shutdownNow();
    }

    protected static void closeQuietly(Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (Exception ignored) {
        }
    }

    protected static String err(Exception e) {
        String m = e.getMessage();
        return m == null ? e.getClass().getSimpleName() : m;
    }
}
