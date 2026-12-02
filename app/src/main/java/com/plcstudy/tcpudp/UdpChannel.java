package com.plcstudy.tcpudp;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Arrays;

/** UDP 송수신 (브로드캐스트 허용) */
public class UdpChannel extends Channel {
    private final String host;
    private final int remotePort;
    private final int localPort;
    private volatile DatagramSocket socket;

    public UdpChannel(String host, int remotePort, int localPort, Listener l) {
        super(l);
        this.host = host;
        this.remotePort = remotePort;
        this.localPort = localPort;
    }

    @Override public String proto() { return "UDP"; }

    @Override
    public void start() {
        if (running) return;
        running = true;
        setState(CONNECTING, null);
        new Thread(() -> {
            DatagramSocket ds = null;
            try {
                ds = new DatagramSocket(null);
                ds.setReuseAddress(true);
                ds.setBroadcast(true);
                ds.bind(new InetSocketAddress(localPort));
                socket = ds;
                setState(ACTIVE, "로컬 " + localPort);
                listener.onMessage(this, false, "UDP 열림 — 로컬 포트 " + localPort + ", 상대 " + host + ":" + remotePort);
                byte[] buf = new byte[65535];
                while (running) {
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    ds.receive(p);
                    String peer = p.getAddress().getHostAddress() + ":" + p.getPort();
                    listener.onData(this, peer, Arrays.copyOfRange(p.getData(), p.getOffset(), p.getOffset() + p.getLength()));
                }
            } catch (IOException e) {
                if (running) listener.onMessage(this, true, "UDP 오류: " + err(e));
            } finally {
                running = false;
                closeQuietly(ds);
                socket = null;
                setState(IDLE, null);
            }
        }, "udp").start();
    }

    @Override
    public void stop() {
        if (!running) return;
        running = false;
        listener.onMessage(this, false, "UDP를 닫았습니다");
        closeQuietly(socket);
    }

    @Override
    public void send(byte[] data) {
        sender.execute(() -> {
            DatagramSocket ds = socket;
            if (ds == null) {
                listener.onMessage(this, true, "UDP가 열려 있지 않습니다");
                return;
            }
            try {
                InetAddress a = InetAddress.getByName(host);
                ds.send(new DatagramPacket(data, data.length, a, remotePort));
                listener.onSent(this, host + ":" + remotePort, data);
            } catch (IOException e) {
                listener.onMessage(this, true, "송신 실패: " + err(e));
            }
        });
    }
}
