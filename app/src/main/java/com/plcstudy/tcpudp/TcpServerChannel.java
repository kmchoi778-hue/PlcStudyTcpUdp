package com.plcstudy.tcpudp;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** TCP 서버: 여러 클라이언트 동시 접속 */
public class TcpServerChannel extends Channel {
    private final int port;
    private final int maxClients;
    private volatile ServerSocket server;
    private final List<Client> clients = new CopyOnWriteArrayList<>();
    private volatile Set<String> targets = null; // null = 전체

    public TcpServerChannel(int port, int maxClients, Listener l) {
        super(l);
        this.port = port;
        this.maxClients = maxClients;
    }

    @Override public String proto() { return "TCP"; }

    public int getPort() { return port; }
    public int getMaxClients() { return maxClients; }

    /** 송신 대상 지정 (null 이면 전체) */
    public void setTargets(Set<String> t) {
        targets = t == null ? null : new HashSet<>(t);
    }

    private class Client {
        final Socket s;
        final String id;
        volatile OutputStream out;

        Client(Socket s) {
            this.s = s;
            this.id = s.getInetAddress().getHostAddress() + ":" + s.getPort();
        }

        void start() {
            new Thread(() -> {
                try {
                    out = s.getOutputStream();
                    InputStream in = s.getInputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while (running && (n = in.read(buf)) > 0) {
                        listener.onData(TcpServerChannel.this, id, Arrays.copyOf(buf, n));
                    }
                } catch (IOException ignored) {
                } finally {
                    closeQuietly(s);
                    if (clients.remove(this)) {
                        listener.onMessage(TcpServerChannel.this, false, "클라이언트 접속 종료: " + id);
                        notifyPeers();
                    }
                }
            }, "tcp-server-client").start();
        }
    }

    private void notifyPeers() {
        List<String> ids = new ArrayList<>();
        for (Client c : clients) ids.add(c.id);
        listener.onPeers(this, ids);
        if (running && state == ACTIVE) listener.onState(this, ACTIVE, "포트 " + port);
    }

    @Override
    public void start() {
        if (running) return;
        running = true;
        setState(CONNECTING, null);
        new Thread(() -> {
            ServerSocket ss = null;
            try {
                ss = new ServerSocket();
                ss.setReuseAddress(true);
                ss.bind(new InetSocketAddress(port));
                server = ss;
                setState(ACTIVE, "포트 " + port);
                listener.onMessage(this, false, "포트 " + port + " 에서 접속 대기 중 (최대 " + maxClients + "대)");
                while (running) {
                    Socket s = ss.accept();
                    if (clients.size() >= maxClients) {
                        listener.onMessage(this, true, "최대 " + maxClients + "대 초과 — 접속 거부: "
                                + s.getInetAddress().getHostAddress());
                        closeQuietly(s);
                        continue;
                    }
                    s.setTcpNoDelay(true);
                    Client c = new Client(s);
                    clients.add(c);
                    listener.onMessage(this, false, "클라이언트 접속: " + c.id);
                    notifyPeers();
                    c.start();
                }
            } catch (IOException e) {
                if (running) listener.onMessage(this, true, "서버 오류: " + err(e));
            } finally {
                running = false;
                closeQuietly(ss);
                for (Client c : clients) closeQuietly(c.s);
                clients.clear();
                listener.onPeers(this, new ArrayList<>());
                setState(IDLE, null);
            }
        }, "tcp-server").start();
    }

    @Override
    public void stop() {
        if (!running) return;
        running = false;
        listener.onMessage(this, false, "서버를 종료했습니다");
        closeQuietly(server);
        for (Client c : clients) closeQuietly(c.s);
    }

    @Override
    public void send(byte[] data) {
        sender.execute(() -> {
            Set<String> t = targets;
            int count = 0;
            String last = null;
            for (Client c : clients) {
                if (t != null && !t.contains(c.id)) continue;
                OutputStream o = c.out;
                if (o == null) continue;
                try {
                    o.write(data);
                    o.flush();
                    count++;
                    last = c.id;
                } catch (IOException e) {
                    listener.onMessage(this, true, "송신 실패 (" + c.id + "): " + err(e));
                }
            }
            if (count == 0) {
                listener.onMessage(this, true, "송신할 클라이언트가 없습니다");
            } else {
                listener.onSent(this, count == 1 ? last : ("클라이언트 " + count + "대"), data);
            }
        });
    }
}
