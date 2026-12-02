package com.plcstudy.tcpudp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Menu;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.Switch;
import android.widget.TextView;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** TCP 클라이언트 / TCP 서버 / UDP / TCP서버+UDP 통신 화면 */
public class CommActivity extends Activity implements Channel.Listener {

    public static final String EXTRA_MODE = "mode";
    public static final String M_CLIENT = "tcp_client";
    public static final String M_SERVER = "tcp_server";
    public static final String M_UDP = "udp";
    public static final String M_COMBO = "tcp_udp";

    private static final int REQ_SAVE = 101;
    private static final int MACRO_COUNT = 4;

    private String mode;
    private String title;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences sp;

    private final ArrayList<LogEntry> logs = new ArrayList<>();
    private LogAdapter adapter;

    private ListView lvLog;
    private TextView tvEmpty, tvStatus, tvStats, tvMyIp, tvPeers;
    private TextView chipHex, chipTerm, chipTcp, chipUdp;
    private View statusDot;
    private EditText etIp, etPort, etLocal, etLocal2, etSend, etInterval;
    private Button btnConnect;
    private Switch swRepeat;
    private LinearLayout llPeerChips, llMacros;

    private final List<Channel> channels = new ArrayList<>();
    private TcpClientChannel tcpClient;
    private TcpServerChannel tcpServer;
    private UdpChannel udp;

    private List<String> peers = new ArrayList<>();
    private final Set<String> selectedPeers = new HashSet<>();
    private boolean allPeers = true;
    private boolean sendViaUdp = false;

    private long txBytes, rxBytes;
    private boolean hexMode, localEcho, clearOnSend;
    private String term, charsetName;
    private int maxLines;
    private int repeatInterval = 1000;

    // ------------------------------------------------------------------ 생명주기

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_comm);
        sp = Prefs.get(this);

        mode = getIntent().getStringExtra(EXTRA_MODE);
        if (mode == null) mode = M_CLIENT;

        lvLog = findViewById(R.id.lvLog);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvStatus = findViewById(R.id.tvStatus);
        statusDot = findViewById(R.id.statusDot);
        tvStats = findViewById(R.id.tvStats);
        tvMyIp = findViewById(R.id.tvMyIp);
        tvPeers = findViewById(R.id.tvPeers);
        chipHex = findViewById(R.id.chipHex);
        chipTerm = findViewById(R.id.chipTerm);
        chipTcp = findViewById(R.id.chipTcp);
        chipUdp = findViewById(R.id.chipUdp);
        etIp = findViewById(R.id.etIp);
        etPort = findViewById(R.id.etPort);
        etLocal = findViewById(R.id.etLocal);
        etLocal2 = findViewById(R.id.etLocal2);
        etSend = findViewById(R.id.etSend);
        etInterval = findViewById(R.id.etInterval);
        btnConnect = findViewById(R.id.btnConnect);
        swRepeat = findViewById(R.id.swRepeat);
        llPeerChips = findViewById(R.id.llPeerChips);
        llMacros = findViewById(R.id.llMacros);

        setupMode();
        Ui.setupTopBar(this, title);
        setupTopActions();

        adapter = new LogAdapter(this, logs);
        lvLog.setAdapter(adapter);
        lvLog.setOnItemLongClickListener((parent, view, position, id) -> {
            LogEntry e = logs.get(position);
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(android.content.ClipData.newPlainText("log", e.text));
                Ui.toast(this, "복사했습니다");
            }
            return true;
        });

        // 마지막 입력값 복원
        etIp.setText(sp.getString(mode + "_ip", "192.168.0.10"));
        etPort.setText(sp.getString(mode + "_port", "5000"));
        etLocal.setText(sp.getString(mode + "_local", "5000"));
        etLocal2.setText(sp.getString(mode + "_local2", "5001"));
        etSend.setText(sp.getString(mode + "_send", ""));

        btnConnect.setOnClickListener(v -> {
            if (anyRunning()) disconnectAll();
            else connect();
        });

        findViewById(R.id.btnSend).setOnClickListener(v -> sendFromInput());
        etSend.setOnEditorActionListener((v, actionId, ev) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendFromInput();
                return true;
            }
            return false;
        });

        chipHex.setOnClickListener(v -> {
            hexMode = !hexMode;
            sp.edit().putBoolean(Prefs.HEX, hexMode).apply();
            applyHexUi();
        });
        chipTerm.setOnClickListener(v -> chooseTerm());

        chipTcp.setOnClickListener(v -> { sendViaUdp = false; applySendTargetUi(); });
        chipUdp.setOnClickListener(v -> { sendViaUdp = true; applySendTargetUi(); });
        applySendTargetUi();

        repeatInterval = Prefs.repeatMs(this);
        etInterval.setText(String.valueOf(repeatInterval));
        swRepeat.setOnCheckedChangeListener((b, checked) -> {
            ui.removeCallbacks(repeatTask);
            if (!checked) return;
            int iv;
            try {
                iv = Integer.parseInt(etInterval.getText().toString().trim());
            } catch (NumberFormatException e) {
                iv = 1000;
            }
            if (iv < 10) iv = 10;
            repeatInterval = iv;
            etInterval.setText(String.valueOf(iv));
            sp.edit().putInt(Prefs.REPEAT_MS, iv).apply();
            Channel ch = sendChannel();
            if (ch == null || ch.getState() != Channel.ACTIVE) {
                Ui.toast(this, "먼저 연결하세요");
                b.setChecked(false);
                return;
            }
            Ui.hideKeyboard(this);
            ui.post(repeatTask);
        });

        renderMacros();
        renderPeerChips();
        updateStats();
        updateStatus();
        updateEmpty();
        String myIp = NetUtil.localIp();
        tvMyIp.setText("내 IP " + (myIp == null ? "없음" : myIp));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadSettings();
    }

    @Override
    protected void onPause() {
        super.onPause();
        sp.edit().putString(mode + "_send", etSend.getText().toString()).apply();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        for (Channel ch : channels) ch.dispose();
        channels.clear();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (anyRunning()) {
            new AlertDialog.Builder(this)
                    .setTitle("통신 종료")
                    .setMessage("연결을 끊고 나갈까요?")
                    .setPositiveButton("나가기", (d, w) -> finish())
                    .setNegativeButton("취소", null)
                    .show();
        } else {
            super.onBackPressed();
        }
    }

    // ------------------------------------------------------------------ 화면 구성

    private void setupMode() {
        View rowTarget = findViewById(R.id.rowTarget);
        View rowLocal = findViewById(R.id.rowLocal);
        View boxLocal2 = findViewById(R.id.boxLocal2);
        View panelPeers = findViewById(R.id.panelPeers);
        View panelSendTarget = findViewById(R.id.panelSendTarget);
        TextView tvTargetLabel = findViewById(R.id.tvTargetLabel);
        TextView tvLocalLabel = findViewById(R.id.tvLocalLabel);
        TextView tvLocal2Label = findViewById(R.id.tvLocal2Label);

        switch (mode) {
            case M_SERVER:
                title = "TCP 서버";
                rowTarget.setVisibility(View.GONE);
                ((LinearLayout.LayoutParams) rowLocal.getLayoutParams()).topMargin = 0;
                tvLocalLabel.setText("수신 대기 포트");
                boxLocal2.setVisibility(View.GONE);
                panelPeers.setVisibility(View.VISIBLE);
                panelSendTarget.setVisibility(View.GONE);
                break;
            case M_UDP:
                title = "UDP";
                tvTargetLabel.setText("상대 IP / 포트 (브로드캐스트 가능)");
                tvLocalLabel.setText("로컬 포트");
                boxLocal2.setVisibility(View.GONE);
                panelPeers.setVisibility(View.GONE);
                panelSendTarget.setVisibility(View.GONE);
                break;
            case M_COMBO:
                title = "TCP 서버 + UDP";
                tvTargetLabel.setText("UDP 상대 IP / 포트");
                tvLocalLabel.setText("TCP 수신 포트");
                tvLocal2Label.setText("UDP 로컬 포트");
                panelPeers.setVisibility(View.VISIBLE);
                panelSendTarget.setVisibility(View.VISIBLE);
                break;
            default:
                mode = M_CLIENT;
                title = "TCP 클라이언트";
                tvTargetLabel.setText("서버 IP / 포트");
                rowLocal.setVisibility(View.GONE);
                panelPeers.setVisibility(View.GONE);
                panelSendTarget.setVisibility(View.GONE);
                break;
        }
    }

    private void setupTopActions() {
        findViewById(R.id.statusPill).setVisibility(View.VISIBLE);
        ImageButton btnClear = findViewById(R.id.btnClear);
        ImageButton btnMore = findViewById(R.id.btnMore);
        btnClear.setVisibility(View.VISIBLE);
        btnMore.setVisibility(View.VISIBLE);
        btnClear.setOnClickListener(v -> {
            logs.clear();
            adapter.notifyDataSetChanged();
            updateEmpty();
        });
        btnMore.setOnClickListener(v -> {
            PopupMenu pm = new PopupMenu(this, v);
            Menu m = pm.getMenu();
            m.add(0, 1, 1, "로그 저장 (.txt)");
            m.add(0, 2, 2, "로그 공유");
            m.add(0, 3, 3, "송수신 카운터 초기화");
            m.add(0, 4, 4, "설정");
            pm.setOnMenuItemClickListener(item -> {
                switch (item.getItemId()) {
                    case 1: saveLog(); return true;
                    case 2: shareLog(); return true;
                    case 3: txBytes = 0; rxBytes = 0; updateStats(); return true;
                    case 4: startActivity(new Intent(this, SettingsActivity.class)); return true;
                }
                return false;
            });
            pm.show();
        });
    }

    private void loadSettings() {
        hexMode = Prefs.hex(this);
        term = Prefs.term(this);
        charsetName = Prefs.charset(this);
        localEcho = Prefs.localEcho(this);
        clearOnSend = Prefs.clearOnSend(this);
        maxLines = Math.max(50, Prefs.maxLines(this));
        adapter.showTime = Prefs.showTime(this);
        adapter.showDate = Prefs.showDate(this);
        adapter.showIp = Prefs.showIp(this);
        adapter.showMark = Prefs.showMark(this);
        trimLogs();
        adapter.notifyDataSetChanged();
        applyHexUi();
        chipTerm.setText("종단 " + Prefs.termLabel(term));
        chipTerm.setSelected(!"NONE".equals(term));
        applyKeepScreen();
    }

    private void applyHexUi() {
        chipHex.setSelected(hexMode);
        etSend.setHint(hexMode ? "예) 01 03 00 00 00 0A" : "보낼 데이터  (<CR> <LF> 사용 가능)");
    }

    private void applySendTargetUi() {
        chipTcp.setSelected(!sendViaUdp);
        chipUdp.setSelected(sendViaUdp);
    }

    private void applyKeepScreen() {
        if (anyRunning() && Prefs.keepScreen(this)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void chooseTerm() {
        final String[] keys = {"NONE", "CR", "LF", "CRLF"};
        final String[] labels = {"없음", "CR (0x0D)", "LF (0x0A)", "CR+LF (0x0D 0x0A)"};
        int sel = 0;
        for (int i = 0; i < keys.length; i++) if (keys[i].equals(term)) sel = i;
        new AlertDialog.Builder(this)
                .setTitle("송신 종단문자")
                .setSingleChoiceItems(labels, sel, (d, which) -> {
                    term = keys[which];
                    sp.edit().putString(Prefs.TERM, term).apply();
                    chipTerm.setText("종단 " + Prefs.termLabel(term));
                    chipTerm.setSelected(!"NONE".equals(term));
                    d.dismiss();
                })
                .show();
    }

    private void updateEmpty() {
        tvEmpty.setVisibility(logs.isEmpty() ? View.VISIBLE : View.GONE);
        String how;
        switch (mode) {
            case M_SERVER: how = "포트를 입력하고 [서버 시작]을 누르세요."; break;
            case M_UDP: how = "IP·포트를 입력하고 [UDP 열기]를 누르세요."; break;
            case M_COMBO: how = "포트를 입력하고 [시작]을 누르세요."; break;
            default: how = "서버 IP·포트를 입력하고 [연결]을 누르세요."; break;
        }
        tvEmpty.setText(how + "\n송수신 데이터가 여기에 표시됩니다.\n\n로그를 길게 누르면 복사됩니다.");
    }

    private void updateStats() {
        tvStats.setText("TX " + Codec.formatBytes(txBytes) + "   RX " + Codec.formatBytes(rxBytes));
    }

    private boolean anyRunning() {
        for (Channel ch : channels) if (ch.getState() != Channel.IDLE) return true;
        return false;
    }

    private void updateStatus() {
        boolean connecting = false, active = false;
        for (Channel ch : channels) {
            if (ch.getState() == Channel.CONNECTING) connecting = true;
            if (ch.getState() == Channel.ACTIVE) active = true;
        }
        int color;
        String status, button;
        boolean primary;
        if (connecting) {
            color = getColor(R.color.tx);
            status = "연결 중…";
            button = "취소";
            primary = false;
        } else if (active) {
            color = getColor(R.color.rx);
            primary = false;
            int max = tcpServer != null ? tcpServer.getMaxClients() : Prefs.maxClients(this);
            switch (mode) {
                case M_SERVER:
                    status = peers.size() + "/" + max + " 접속";
                    button = "서버 중지";
                    break;
                case M_UDP:
                    status = "열림";
                    button = "UDP 닫기";
                    break;
                case M_COMBO:
                    boolean udpOn = udp != null && udp.getState() == Channel.ACTIVE;
                    boolean tcpOn = tcpServer != null && tcpServer.getState() == Channel.ACTIVE;
                    status = (tcpOn ? "TCP " + peers.size() + "/" + max : "TCP ✕") + " · " + (udpOn ? "UDP ✓" : "UDP ✕");
                    button = "중지";
                    break;
                default:
                    status = "연결됨";
                    button = "연결 해제";
                    break;
            }
        } else {
            color = getColor(R.color.text3);
            status = "대기";
            primary = true;
            switch (mode) {
                case M_SERVER: button = "서버 시작"; break;
                case M_UDP: button = "UDP 열기"; break;
                case M_COMBO: button = "시작"; break;
                default: button = "연결"; break;
            }
        }
        statusDot.setBackgroundTintList(ColorStateList.valueOf(color));
        tvStatus.setText(status);
        btnConnect.setText(button);
        btnConnect.setBackgroundResource(primary ? R.drawable.bg_btn_primary : R.drawable.bg_btn_danger);
        btnConnect.setTextColor(getColor(primary ? R.color.on_accent : R.color.err));

        boolean idle = !connecting && !active;
        etIp.setEnabled(idle);
        etPort.setEnabled(idle);
        etLocal.setEnabled(idle);
        etLocal2.setEnabled(idle);
        if (idle && swRepeat.isChecked()) swRepeat.setChecked(false);
        applyKeepScreen();
    }

    private void renderPeerChips() {
        llPeerChips.removeAllViews();
        int max = tcpServer != null ? tcpServer.getMaxClients() : Prefs.maxClients(this);
        if (peers.isEmpty()) {
            tvPeers.setText("접속 클라이언트 0/" + max + "  ·  접속을 기다리는 중");
            return;
        }
        tvPeers.setText("접속 클라이언트 " + peers.size() + "/" + max + "  ·  탭하여 송신 대상 선택");
        llPeerChips.addView(Ui.chip(this, "전체", allPeers, v -> {
            allPeers = true;
            selectedPeers.clear();
            applyTargets();
        }));
        for (String p : peers) {
            llPeerChips.addView(Ui.chip(this, p, !allPeers && selectedPeers.contains(p), v -> {
                if (allPeers) {
                    allPeers = false;
                    selectedPeers.clear();
                }
                if (selectedPeers.contains(p)) selectedPeers.remove(p);
                else selectedPeers.add(p);
                if (selectedPeers.isEmpty()) allPeers = true;
                applyTargets();
            }));
        }
    }

    private void applyTargets() {
        if (tcpServer != null) tcpServer.setTargets(allPeers ? null : selectedPeers);
        renderPeerChips();
    }

    // ------------------------------------------------------------------ 빠른 전송(매크로)

    private void renderMacros() {
        llMacros.removeAllViews();
        for (int i = 0; i < MACRO_COUNT; i++) {
            final int idx = i;
            String name = sp.getString("macro" + i + "_name", "");
            String data = sp.getString("macro" + i + "_data", "");
            boolean empty = data.isEmpty();
            TextView b = new TextView(this);
            b.setBackgroundResource(R.drawable.bg_btn_ghost);
            b.setGravity(android.view.Gravity.CENTER);
            b.setSingleLine(true);
            b.setEllipsize(android.text.TextUtils.TruncateAt.END);
            b.setTextSize(12);
            b.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
            b.setText(empty ? "+ 빠른전송 " + (i + 1) : (name.isEmpty() ? "M" + (i + 1) : name));
            b.setTextColor(getColor(empty ? R.color.text3 : R.color.text));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 36), 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(this, 6));
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                String d = sp.getString("macro" + idx + "_data", "");
                if (d.isEmpty()) {
                    editMacro(idx);
                } else {
                    doSend(d, sp.getBoolean("macro" + idx + "_hex", false), false);
                }
            });
            b.setOnLongClickListener(v -> {
                editMacro(idx);
                return true;
            });
            llMacros.addView(b);
        }
    }

    private void editMacro(int idx) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 8), pad, 0);

        EditText etName = new EditText(this);
        etName.setHint("버튼 이름 (예: 운전 지령)");
        etName.setSingleLine(true);
        etName.setText(sp.getString("macro" + idx + "_name", ""));
        box.addView(etName);

        EditText etData = new EditText(this);
        etData.setHint("보낼 데이터");
        etData.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        etData.setTypeface(android.graphics.Typeface.MONOSPACE);
        etData.setText(sp.getString("macro" + idx + "_data", ""));
        box.addView(etData);

        CheckBox cbHex = new CheckBox(this);
        cbHex.setText("HEX 데이터로 보내기");
        cbHex.setChecked(sp.getBoolean("macro" + idx + "_hex", hexMode));
        box.addView(cbHex);

        TextView hint = new TextView(this);
        hint.setText("탭: 바로 송신 · 길게 누르기: 편집");
        hint.setTextColor(getColor(R.color.text3));
        hint.setTextSize(12);
        hint.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), 0, 0);
        box.addView(hint);

        new AlertDialog.Builder(this)
                .setTitle("빠른 전송 " + (idx + 1))
                .setView(box)
                .setPositiveButton("저장", (d, w) -> {
                    String data = etData.getText().toString();
                    if (cbHex.isChecked() && !data.trim().isEmpty()) {
                        try {
                            Codec.parseHex(data);
                        } catch (IllegalArgumentException e) {
                            Ui.toast(this, e.getMessage());
                            return;
                        }
                    }
                    sp.edit()
                            .putString("macro" + idx + "_name", etName.getText().toString().trim())
                            .putString("macro" + idx + "_data", data)
                            .putBoolean("macro" + idx + "_hex", cbHex.isChecked())
                            .apply();
                    renderMacros();
                })
                .setNeutralButton("삭제", (d, w) -> {
                    sp.edit()
                            .remove("macro" + idx + "_name")
                            .remove("macro" + idx + "_data")
                            .remove("macro" + idx + "_hex")
                            .apply();
                    renderMacros();
                })
                .setNegativeButton("취소", null)
                .show();
    }

    // ------------------------------------------------------------------ 연결

    private void connect() {
        String ip = etIp.getText().toString().trim();
        int port = Codec.parsePort(etPort.getText().toString());
        int local = Codec.parsePort(etLocal.getText().toString());
        int local2 = Codec.parsePort(etLocal2.getText().toString());
        boolean needTarget = !M_SERVER.equals(mode);
        boolean needLocal = !M_CLIENT.equals(mode);

        if (needTarget && !Codec.isValidIp(ip)) {
            Ui.toast(this, "IP 주소 형식이 올바르지 않습니다 (예: 192.168.0.10)");
            etIp.requestFocus();
            return;
        }
        if (needTarget && port < 0) {
            Ui.toast(this, "포트는 1 ~ 65535 사이로 입력하세요");
            etPort.requestFocus();
            return;
        }
        if (needLocal && local < 0) {
            Ui.toast(this, "포트는 1 ~ 65535 사이로 입력하세요");
            etLocal.requestFocus();
            return;
        }
        if (M_COMBO.equals(mode) && local2 < 0) {
            Ui.toast(this, "UDP 로컬 포트는 1 ~ 65535 사이로 입력하세요");
            etLocal2.requestFocus();
            return;
        }

        sp.edit()
                .putString(mode + "_ip", ip)
                .putString(mode + "_port", etPort.getText().toString().trim())
                .putString(mode + "_local", etLocal.getText().toString().trim())
                .putString(mode + "_local2", etLocal2.getText().toString().trim())
                .apply();

        for (Channel ch : channels) ch.dispose();
        channels.clear();
        tcpClient = null;
        tcpServer = null;
        udp = null;
        peers = new ArrayList<>();
        selectedPeers.clear();
        allPeers = true;

        switch (mode) {
            case M_SERVER:
                tcpServer = new TcpServerChannel(local, Prefs.maxClients(this), this);
                channels.add(tcpServer);
                break;
            case M_UDP:
                udp = new UdpChannel(ip, port, local, this);
                channels.add(udp);
                break;
            case M_COMBO:
                tcpServer = new TcpServerChannel(local, Prefs.maxClients(this), this);
                udp = new UdpChannel(ip, port, local2, this);
                channels.add(tcpServer);
                channels.add(udp);
                break;
            default:
                tcpClient = new TcpClientChannel(ip, port, this);
                channels.add(tcpClient);
                break;
        }
        Ui.hideKeyboard(this);
        for (Channel ch : channels) ch.start();
        renderPeerChips();
        updateStatus();
    }

    private void disconnectAll() {
        ui.removeCallbacks(repeatTask);
        if (swRepeat.isChecked()) swRepeat.setChecked(false);
        for (Channel ch : channels) ch.stop();
        updateStatus();
    }

    // ------------------------------------------------------------------ 송신

    private Channel sendChannel() {
        switch (mode) {
            case M_SERVER: return tcpServer;
            case M_UDP: return udp;
            case M_COMBO: return sendViaUdp ? udp : tcpServer;
            default: return tcpClient;
        }
    }

    private void sendFromInput() {
        doSend(etSend.getText().toString(), hexMode, true);
    }

    private boolean doSend(String text, boolean hex, boolean fromInput) {
        Channel ch = sendChannel();
        if (ch == null || ch.getState() != Channel.ACTIVE) {
            Ui.toast(this, "먼저 연결하세요");
            return false;
        }
        if (text.trim().isEmpty() && "NONE".equals(term)) {
            Ui.toast(this, "보낼 데이터를 입력하세요");
            return false;
        }
        byte[] data;
        try {
            data = Codec.encode(text, hex, term, charsetName);
        } catch (IllegalArgumentException e) {
            Ui.toast(this, e.getMessage());
            return false;
        }
        ch.send(data);
        if (fromInput && clearOnSend) etSend.setText("");
        return true;
    }

    private final Runnable repeatTask = new Runnable() {
        @Override
        public void run() {
            if (!swRepeat.isChecked()) return;
            if (!doSend(etSend.getText().toString(), hexMode, false)) {
                swRepeat.setChecked(false);
                return;
            }
            ui.postDelayed(this, repeatInterval);
        }
    };

    // ------------------------------------------------------------------ 로그

    private String display(byte[] data) {
        return hexMode ? Codec.toHex(data) : Codec.toText(data, charsetName);
    }

    private String protoTag(Channel ch) {
        return M_COMBO.equals(mode) ? ch.proto() : null;
    }

    private void addLog(LogEntry e) {
        logs.add(e);
        trimLogs();
        adapter.notifyDataSetChanged();
        updateEmpty();
    }

    private void trimLogs() {
        int over = logs.size() - maxLines;
        if (over > 0) logs.subList(0, over).clear();
    }

    private String buildLogText() {
        StringBuilder sb = new StringBuilder();
        sb.append("PLC STUDY TCP/UDP 테스트 툴 - ").append(title).append('\n');
        sb.append("youtube.com/@plcstudy\n\n");
        for (LogEntry e : logs) sb.append(adapter.toLine(e)).append('\n');
        return sb.toString();
    }

    private void saveLog() {
        if (logs.isEmpty()) {
            Ui.toast(this, "저장할 로그가 없습니다");
            return;
        }
        String stamp = new SimpleDateFormat("yyMMdd_HHmm", Locale.US).format(new Date());
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TITLE, "PLCSTUDY_" + mode + "_log_" + stamp + "_v1.txt");
        try {
            startActivityForResult(i, REQ_SAVE);
        } catch (Exception e) {
            Ui.toast(this, "파일 저장 화면을 열 수 없습니다");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_SAVE || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            if (os == null) throw new java.io.IOException("파일을 열 수 없습니다");
            os.write(buildLogText().getBytes(StandardCharsets.UTF_8));
            Ui.toast(this, "로그를 저장했습니다");
        } catch (Exception e) {
            Ui.toast(this, "저장 실패: " + e.getMessage());
        }
    }

    private void shareLog() {
        if (logs.isEmpty()) {
            Ui.toast(this, "공유할 로그가 없습니다");
            return;
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "PLC STUDY TCP/UDP 로그");
        i.putExtra(Intent.EXTRA_TEXT, buildLogText());
        startActivity(Intent.createChooser(i, "로그 공유"));
    }

    // ------------------------------------------------------------------ Channel.Listener (백그라운드 스레드)

    @Override
    public void onState(Channel ch, int state, String info) {
        ui.post(() -> {
            if (!channels.contains(ch)) return;
            updateStatus();
        });
    }

    @Override
    public void onData(Channel ch, String peer, byte[] data) {
        ui.post(() -> {
            if (!channels.contains(ch)) return;
            rxBytes += data.length;
            updateStats();
            addLog(new LogEntry(LogEntry.RX, protoTag(ch), peer, display(data)));
        });
    }

    @Override
    public void onSent(Channel ch, String peer, byte[] data) {
        ui.post(() -> {
            if (!channels.contains(ch)) return;
            txBytes += data.length;
            updateStats();
            if (localEcho) addLog(new LogEntry(LogEntry.TX, protoTag(ch), peer, display(data)));
        });
    }

    @Override
    public void onPeers(Channel ch, List<String> list) {
        if (!(ch instanceof TcpServerChannel)) return;
        final List<String> copy = new ArrayList<>(list);
        ui.post(() -> {
            if (ch != tcpServer) return;
            peers = copy;
            selectedPeers.retainAll(peers);
            if (selectedPeers.isEmpty()) allPeers = true;
            tcpServer.setTargets(allPeers ? null : selectedPeers);
            renderPeerChips();
            updateStatus();
        });
    }

    @Override
    public void onMessage(Channel ch, boolean error, String msg) {
        ui.post(() -> {
            if (!channels.contains(ch)) return;
            addLog(new LogEntry(error ? LogEntry.ERR : LogEntry.SYS, protoTag(ch), null, msg));
        });
    }
}
