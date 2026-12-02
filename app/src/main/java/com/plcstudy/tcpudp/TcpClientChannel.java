package com.plcstudy.tcpudp;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Arrays;
import java.util.Collections;

public class TcpClientChannel extends Channel {
    private final String host;
    private final int port;
    private volatile Socket socket;
    private volatile OutputStream out;
    private final String peer;

    public TcpClientChannel(String host, int port, Listener l) {
        super(l);
        this.host = host;
        this.port = port;
        this.peer = host + ":" + port;
    }

    @Override public String proto() { return "TCP"; }

    @Override
    public void start() {
        if (running) return;
        running = true;
        setState(CONNECTING, peer);
        Thread t = new Thread(() -> {
            Socket s = new Socket();
            socket = s;
            try {
                s.connect(new InetSocketAddress(host, port), 5000);
                s.setTcpNoDelay(true);
                s.setKeepAlive(true);
                out = s.getOutputStream();
                setState(ACTIVE, peer);
                listener.onPeers(this, Collections.singletonList(peer));
                listener.onMessage(this, false, "서버에 연결되었습니다 (" + peer + ")");
                InputStream in = s.getInputStream();
                byte[] buf = new byte[8192];
                int n;
                while (running && (n = in.read(buf)) > 0) {
                    listener.onData(this, peer, Arrays.copyOf(buf, n));
                }
                if (running) listener.onMessage(this, false, "상대방이 연결을 종료했습니다");
            } catch (IOException e) {
                if (running) listener.onMessage(this, true, "연결 실패/끊김: " + err(e));
            } finally {
                running = false;
                out = null;
                closeQuietly(s);
                listener.onPeers(this, Collections.emptyList());
                setState(IDLE, null);
            }
        }, "tcp-client");
        t.start();
    }

    @Override
    public void stop() {
        if (!running) return;
        running = false;
        listener.onMessage(this, false, "연결을 해제했습니다");
        closeQuietly(socket);
    }

    @Override
    public void send(byte[] data) {
        sender.execute(() -> {
            OutputStream o = out;
            if (o == null) {
                listener.onMessage(this, true, "연결되어 있지 않습니다");
                return;
            }
            try {
                o.write(data);
                o.flush();
                listener.onSent(this, peer, data);
            } catch (IOException e) {
                listener.onMessage(this, true, "송신 실패: " + err(e));
            }
        });
    }
}
