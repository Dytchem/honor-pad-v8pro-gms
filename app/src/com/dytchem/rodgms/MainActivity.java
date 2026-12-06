package com.dytchem.rodgms;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONObject;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final int REQ_SHIZUKU = 1001;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private IShellWorker worker;
    private boolean bindingService = false;
    private boolean busy = false;
    private boolean returnedFromRescan = false;

    private TextView badgeStatus;
    private View badgeDot;
    private LinearLayout badgeBox;

    private TextView valShizuku, subShizuku;
    private View dotShizuku;
    private TextView valGms, subGms;
    private View dotGms;
    private TextView valVending, subVending;
    private View dotVending;
    private TextView valCache, subCache;
    private View dotCache;

    private TextView txtHint;
    private TextView txtLog;
    private ScrollView logScroll;
    private Button btnPrimary;
    private Button btnSecondary;
    private Button btnTertiary;
    private TextView btnRefresh;

    private final Shizuku.UserServiceArgs workerArgs =
            new Shizuku.UserServiceArgs(new ComponentName("com.dytchem.rodgms", ShellWorker.class.getName()))
                    .daemon(false)
                    .processNameSuffix("shell_worker")
                    .debuggable(false)
                    .version(2);

    private final ServiceConnection workerConn = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            bindingService = false;
            worker = IShellWorker.Stub.asInterface(service);
            appendLog("已连接 Shizuku ShellWorker (uid=2000)");
            refreshStatus();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            bindingService = false;
            worker = null;
            refreshUiDisconnected();
        }
    };

    private final Shizuku.OnBinderReceivedListener binderReceivedListener = () -> ui.post(this::checkAndBindShizuku);
    private final Shizuku.OnBinderDeadListener binderDeadListener = () -> ui.post(() -> {
        worker = null;
        bindingService = false;
        refreshUiDisconnected();
    });
    private final Shizuku.OnRequestPermissionResultListener permListener = (requestCode, grantResult) -> {
        if (requestCode == REQ_SHIZUKU) {
            ui.post(() -> {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    appendLog("Shizuku 授权成功");
                    checkAndBindShizuku();
                } else {
                    appendLog("Shizuku 授权被拒绝，请允许本应用访问 Shizuku");
                    refreshUiDisconnected();
                }
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        returnedFromRescan = getIntent() != null && getIntent().getBooleanExtra("from_rescan", false);
        buildUi();
        configureSystemBars();
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener);
        Shizuku.addBinderDeadListener(binderDeadListener);
        Shizuku.addRequestPermissionResultListener(permListener);
        if (returnedFromRescan) {
            appendLog("系统框架重载已完成，正在确认 GMS 与 Play 状态...");
        }
        checkAndBindShizuku();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getBooleanExtra("from_rescan", false)) {
            returnedFromRescan = true;
            busy = false;
            appendLog("检测到系统框架重扫完成，正在读取最终结果...");
            checkAndBindShizuku();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!busy) {
            checkAndBindShizuku();
        }
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener);
        Shizuku.removeBinderDeadListener(binderDeadListener);
        Shizuku.removeRequestPermissionResultListener(permListener);
        try {
            if (worker != null) {
                Shizuku.unbindUserService(workerArgs, workerConn, true);
            }
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    private void configureSystemBars() {
        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#070B14"));
        w.setNavigationBarColor(Color.parseColor("#070B14"));
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                c.setSystemBarsAppearance(0,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS |
                                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        }
    }

    private void buildUi() {
        FrameLayout outer = new FrameLayout(this);
        outer.setBackgroundColor(Color.parseColor("#070B14"));

        ScrollView pageScroll = new ScrollView(this);
        pageScroll.setFillViewport(true);
        outer.addView(pageScroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int widthDp = Math.round(dm.widthPixels / dm.density);
        int containerMaxPx = widthDp > 720 ? dp(680) : LinearLayout.LayoutParams.MATCH_PARENT;

        FrameLayout centerWrap = new FrameLayout(this);
        pageScroll.addView(centerWrap, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, dp(22), pad, dp(24));
        FrameLayout.LayoutParams rootLp = new FrameLayout.LayoutParams(
                containerMaxPx, FrameLayout.LayoutParams.MATCH_PARENT);
        rootLp.gravity = Gravity.CENTER_HORIZONTAL;
        centerWrap.addView(root, rootLp);

        // --- Hero Header Card ---
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), dp(20), dp(20), dp(18));
        header.setBackground(gradientCard("#111B33", "#0D1528", "#263554", 20));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(54), dp(54));
        iconLp.rightMargin = dp(14);
        icon.setLayoutParams(iconLp);
        topRow.addView(icon);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        title.setText("ROD GMS 助手");
        title.setTextColor(Color.parseColor("#F8FAFC"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(null, Typeface.BOLD);
        titleCol.addView(title);

        TextView sub = new TextView(this);
        sub.setText("HONOR Pad V8 Pro · 原生 Google Play 一键恢复");
        sub.setTextColor(Color.parseColor("#94A3B8"));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        sub.setPadding(0, dp(3), 0, 0);
        titleCol.addView(sub);
        topRow.addView(titleCol);
        header.addView(topRow);

        // Status pill inside header
        LinearLayout pillRow = new LinearLayout(this);
        pillRow.setOrientation(LinearLayout.HORIZONTAL);
        pillRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        prLp.topMargin = dp(14);
        pillRow.setLayoutParams(prLp);

        badgeBox = new LinearLayout(this);
        badgeBox.setOrientation(LinearLayout.HORIZONTAL);
        badgeBox.setGravity(Gravity.CENTER_VERTICAL);
        badgeBox.setPadding(dp(12), dp(6), dp(14), dp(6));
        badgeBox.setBackground(rounded("#17243D", "#3B82F6", 20));

        badgeDot = new View(this);
        LinearLayout.LayoutParams bdLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        bdLp.rightMargin = dp(8);
        badgeDot.setLayoutParams(bdLp);
        badgeDot.setBackground(circle("#60A5FA"));
        badgeBox.addView(badgeDot);

        badgeStatus = new TextView(this);
        badgeStatus.setText("正在检查设备状态...");
        badgeStatus.setTextColor(Color.parseColor("#93C5FD"));
        badgeStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        badgeStatus.setTypeface(null, Typeface.BOLD);
        badgeBox.addView(badgeStatus);
        pillRow.addView(badgeBox);

        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        pillRow.addView(spacer);

        TextView chipKernel = new TextView(this);
        chipKernel.setText("MagicOS 8 · SDK 34");
        chipKernel.setTextColor(Color.parseColor("#64748B"));
        chipKernel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        chipKernel.setTypeface(Typeface.MONOSPACE);
        pillRow.addView(chipKernel);

        header.addView(pillRow);
        root.addView(header);

        // --- 2x2 Metric Grid ---
        LinearLayout gridRow1 = new LinearLayout(this);
        gridRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams gr1Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gr1Lp.topMargin = dp(14);
        gridRow1.setLayoutParams(gr1Lp);

        MetricCard c1 = makeMetricCard("Shizuku 通道", true);
        dotShizuku = c1.dot; valShizuku = c1.val; subShizuku = c1.sub;
        gridRow1.addView(c1.box);

        MetricCard c2 = makeMetricCard("GMS 核心挂载", false);
        dotGms = c2.dot; valGms = c2.val; subGms = c2.sub;
        gridRow1.addView(c2.box);
        root.addView(gridRow1);

        LinearLayout gridRow2 = new LinearLayout(this);
        gridRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams gr2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gr2Lp.topMargin = dp(10);
        gridRow2.setLayoutParams(gr2Lp);

        MetricCard c3 = makeMetricCard("Google Play", true);
        dotVending = c3.dot; valVending = c3.val; subVending = c3.sub;
        gridRow2.addView(c3.box);

        MetricCard c4 = makeMetricCard("Play 离线缓存", false);
        dotCache = c4.dot; valCache = c4.val; subCache = c4.sub;
        gridRow2.addView(c4.box);
        root.addView(gridRow2);

        // --- Primary & Secondary Controls ---
        btnPrimary = makeButton("检查中...", "#2563EB", "#1D4ED8", "#3B82F6", "#FFFFFF", 56, 16);
        LinearLayout.LayoutParams pLp = (LinearLayout.LayoutParams) btnPrimary.getLayoutParams();
        pLp.topMargin = dp(16);
        root.addView(btnPrimary);

        txtHint = new TextView(this);
        txtHint.setText("每次重启仅需 1 次恢复，完成后自动回到此界面");
        txtHint.setTextColor(Color.parseColor("#64748B"));
        txtHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        txtHint.setGravity(Gravity.CENTER);
        txtHint.setPadding(0, dp(7), 0, dp(2));
        root.addView(txtHint);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = dp(10);
        row2.setLayoutParams(r2Lp);

        btnSecondary = makeButton("仅放行网络 · 不重载", "#131D33", "#0F172A", "#263554", "#CBD5E1", 46, 12);
        btnSecondary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        sLp.rightMargin = dp(5);
        btnSecondary.setLayoutParams(sLp);
        row2.addView(btnSecondary);

        btnTertiary = makeButton("刷新缓存与权限", "#131D33", "#0F172A", "#263554", "#CBD5E1", 46, 12);
        btnTertiary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        tLp.leftMargin = dp(5);
        btnTertiary.setLayoutParams(tLp);
        row2.addView(btnTertiary);
        root.addView(row2);

        // --- Console Log Card ---
        LinearLayout logBar = new LinearLayout(this);
        logBar.setOrientation(LinearLayout.HORIZONTAL);
        logBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lbLp.topMargin = dp(16);
        lbLp.bottomMargin = dp(6);
        logBar.setLayoutParams(lbLp);

        TextView logTitle = new TextView(this);
        logTitle.setText("实时执行日志");
        logTitle.setTextColor(Color.parseColor("#94A3B8"));
        logTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        logTitle.setTypeface(null, Typeface.BOLD);
        logTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        logBar.addView(logTitle);

        btnRefresh = new TextView(this);
        btnRefresh.setText("↻ 刷新状态");
        btnRefresh.setTextColor(Color.parseColor("#60A5FA"));
        btnRefresh.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        btnRefresh.setPadding(dp(10), dp(4), dp(10), dp(4));
        btnRefresh.setBackground(rounded("#111B33", "#1E293B", 12));
        btnRefresh.setOnClickListener(v -> refreshStatus());
        logBar.addView(btnRefresh);
        root.addView(logBar);

        logScroll = new ScrollView(this);
        logScroll.setBackground(rounded("#050811", "#1B253B", 14));
        logScroll.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(220), 1f);
        logScroll.setLayoutParams(scLp);

        txtLog = new TextView(this);
        txtLog.setTextColor(Color.parseColor("#BAE6FD"));
        txtLog.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        txtLog.setLineSpacing(dp(2), 1.0f);
        txtLog.setTypeface(Typeface.MONOSPACE);
        logScroll.addView(txtLog);
        root.addView(logScroll);

        setContentView(outer);
    }

    private static final class MetricCard {
        LinearLayout box;
        View dot;
        TextView val;
        TextView sub;
    }

    private MetricCard makeMetricCard(String labelText, boolean leftInRow) {
        MetricCard mc = new MetricCard();
        mc.box = new LinearLayout(this);
        mc.box.setOrientation(LinearLayout.VERTICAL);
        mc.box.setPadding(dp(14), dp(12), dp(14), dp(12));
        mc.box.setBackground(rounded("#10182C", "#1E2B45", 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (leftInRow) {
            lp.rightMargin = dp(5);
        } else {
            lp.leftMargin = dp(5);
        }
        mc.box.setLayoutParams(lp);

        LinearLayout labelRow = new LinearLayout(this);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setGravity(Gravity.CENTER_VERTICAL);

        mc.dot = new View(this);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(7), dp(7));
        dLp.rightMargin = dp(6);
        mc.dot.setLayoutParams(dLp);
        mc.dot.setBackground(circle("#64748B"));
        labelRow.addView(mc.dot);

        TextView lbl = new TextView(this);
        lbl.setText(labelText);
        lbl.setTextColor(Color.parseColor("#94A3B8"));
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        labelRow.addView(lbl);
        mc.box.addView(labelRow);

        mc.val = new TextView(this);
        mc.val.setText("检测中...");
        mc.val.setTextColor(Color.parseColor("#F1F5F9"));
        mc.val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        mc.val.setTypeface(null, Typeface.BOLD);
        mc.val.setSingleLine(true);
        mc.val.setEllipsize(TextUtils.TruncateAt.END);
        mc.val.setPadding(0, dp(6), 0, dp(2));
        mc.box.addView(mc.val);

        mc.sub = new TextView(this);
        mc.sub.setText("—");
        mc.sub.setTextColor(Color.parseColor("#64748B"));
        mc.sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        mc.sub.setSingleLine(true);
        mc.sub.setEllipsize(TextUtils.TruncateAt.END);
        mc.box.addView(mc.sub);

        return mc;
    }

    private Button makeButton(String text, String topHex, String botHex, String strokeHex,
                              String fgHex, int heightDp, int radiusDp) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.parseColor(fgHex));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        b.setTypeface(null, Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setBackground(gradientCard(topHex, botHex, strokeHex, radiusDp));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp));
        b.setLayoutParams(lp);
        return b;
    }

    private GradientDrawable rounded(String fillHex, String strokeHex, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(fillHex));
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(1), Color.parseColor(strokeHex));
        return gd;
    }

    private GradientDrawable gradientCard(String topHex, String botHex, String strokeHex, int radiusDp) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor(topHex), Color.parseColor(botHex)});
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(1), Color.parseColor(strokeHex));
        return gd;
    }

    private GradientDrawable circle(String hex) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(Color.parseColor(hex));
        return gd;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private void appendLog(String msg) {
        ui.post(() -> {
            txtLog.append("• " + msg + "\n");
            logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
        });
    }

    private void setBadge(String text, String bgHex, String borderHex, String fgHex, String dotHex) {
        badgeStatus.setText(text);
        badgeStatus.setTextColor(Color.parseColor(fgHex));
        badgeBox.setBackground(rounded(bgHex, borderHex, 20));
        badgeDot.setBackground(circle(dotHex));
    }

    private void setMetric(View dot, TextView val, TextView sub,
                           String dotHex, String vText, String vHex, String sText) {
        dot.setBackground(circle(dotHex));
        val.setText(vText);
        val.setTextColor(Color.parseColor(vHex));
        sub.setText(sText);
    }

    private void checkAndBindShizuku() {
        if (!Shizuku.pingBinder()) {
            refreshUiDisconnected();
            return;
        }
        try {
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                setMetric(dotShizuku, valShizuku, subShizuku, "#F59E0B", "等待授权", "#FCD34D", "请点击【始终允许】");
                setBadge("需要授权 Shizuku", "#2B1E0D", "#F59E0B", "#FCD34D", "#FBBF24");
                btnPrimary.setEnabled(true);
                btnPrimary.setText("授权使用 Shizuku");
                btnPrimary.setBackground(gradientCard("#D97706", "#B45309", "#F59E0B", 16));
                btnPrimary.setOnClickListener(v -> Shizuku.requestPermission(REQ_SHIZUKU));
                Shizuku.requestPermission(REQ_SHIZUKU);
                return;
            }
        } catch (Throwable t) {
            refreshUiDisconnected();
            return;
        }

        setMetric(dotShizuku, valShizuku, subShizuku, "#34D399", "已就绪", "#6EE7B7", "正在连接 UserService...");
        if (worker == null && !bindingService) {
            bindingService = true;
            try {
                Shizuku.bindUserService(workerArgs, workerConn);
            } catch (Throwable t) {
                bindingService = false;
                appendLog("绑定 Shizuku UserService 失败: " + t.getMessage());
            }
        } else if (worker != null) {
            refreshStatus();
        }
    }

    private void refreshUiDisconnected() {
        setMetric(dotShizuku, valShizuku, subShizuku, "#F59E0B", "未启动", "#FCD34D", "需先开启无线调试并启动 Shizuku");
        setMetric(dotGms, valGms, subGms, "#64748B", "待连接", "#94A3B8", "等待 Shizuku 就绪");
        setMetric(dotVending, valVending, subVending, "#64748B", "待连接", "#94A3B8", "—");
        setMetric(dotCache, valCache, subCache, "#64748B", "待连接", "#94A3B8", "—");

        setBadge("等待 Shizuku 启动", "#2B1E0D", "#F59E0B", "#FCD34D", "#FBBF24");
        btnPrimary.setEnabled(true);
        btnPrimary.setText("打开 Shizuku 并点击【启动】");
        btnPrimary.setBackground(gradientCard("#D97706", "#B45309", "#F59E0B", 16));
        txtHint.setText("启动 Shizuku 后切换回本页面即可自动识别");
        btnPrimary.setOnClickListener(v -> {
            Intent it = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (it != null) {
                startActivity(it);
            } else {
                appendLog("未找到 Shizuku 应用，请先安装 Shizuku");
            }
        });
        btnSecondary.setEnabled(false);
        btnTertiary.setEnabled(false);
    }

    private void refreshStatus() {
        if (worker == null) return;
        new Thread(() -> {
            try {
                String jsonStr = worker.getStatusJson(getPackageCodePath());
                JSONObject j = new JSONObject(jsonStr);
                ui.post(() -> applyStatus(j));
            } catch (Exception e) {
                appendLog("读取状态失败: " + e.getMessage());
            }
        }).start();
    }

    private static String shortVer(String full) {
        if (full == null || full.isEmpty()) return "未知";
        int idx = full.indexOf(' ');
        return idx > 0 ? full.substring(0, idx) : full;
    }

    private void applyStatus(JSONObject j) {
        boolean mounted = j.optBoolean("gmsMounted", false);
        String gmsVer = shortVer(j.optString("gmsVersion", ""));
        String vendVer = shortVer(j.optString("vendingVersion", ""));
        String cachedVer = j.optString("vendingCachedVersion", "");
        String cacheCnt = j.optString("vendingCacheCount", "0");
        boolean glReady = j.optBoolean("glReady", false);
        boolean gmsSysReady = j.optBoolean("gmsSysReady", false);
        boolean wl = j.optBoolean("whitelisted", false);
        boolean lockActive = j.optBoolean("lockActive", false);
        String state = j.optString("restoreState", "");
        String postTail = j.optString("postLogTail", "");

        setMetric(dotShizuku, valShizuku, subShizuku, "#10B981", "已连接", "#6EE7B7", "uid=2000 (shell)");

        if (mounted) {
            setMetric(dotGms, valGms, subGms, "#10B981", "已系统级挂载", "#6EE7B7", "GMS " + gmsVer);
            setMetric(dotVending, valVending, subVending,
                    wl ? "#10B981" : "#F59E0B",
                    vendVer,
                    wl ? "#6EE7B7" : "#FCD34D",
                    wl ? "省电白名单 · 权限就绪" : "请点右下角补全白名单");
        } else {
            setMetric(dotGms, valGms, subGms, "#F59E0B", "未挂载", "#FCD34D",
                    (gmsSysReady && glReady) ? "本地资源与提权模块就绪" : "缺少 gl_sdy 或 gms_sys");
            setMetric(dotVending, valVending, subVending, "#64748B", "待挂载", "#94A3B8", "恢复后自动生效");
        }

        if (!cachedVer.isEmpty()) {
            setMetric(dotCache, valCache, subCache, "#10B981", "已自动缓存", "#6EE7B7",
                    cacheCnt + " 个分包 · vc=" + cachedVer);
        } else {
            setMetric(dotCache, valCache, subCache, "#64748B", "待生成", "#94A3B8", "Play 商店更新后自动缓存");
        }

        if (returnedFromRescan && mounted) {
            returnedFromRescan = false;
            if (!postTail.isEmpty()) {
                appendLog("--- 最近重扫日志 ---\n" + postTail.trim());
            }
        }

        if (lockActive && !mounted) {
            setBadge("后台恢复执行中 (" + state + ")", "#17243D", "#3B82F6", "#93C5FD", "#60A5FA");
            btnPrimary.setEnabled(false);
            btnPrimary.setText("后台恢复中，请稍候...");
            btnSecondary.setEnabled(false);
            btnTertiary.setEnabled(false);
            return;
        }

        btnSecondary.setEnabled(true);
        btnTertiary.setEnabled(true);
        btnSecondary.setOnClickListener(v -> triggerAction("unblock_only", "执行 HAware 网络放行（不重载桌面）..."));
        btnTertiary.setOnClickListener(v -> triggerAction("grant_perms", "同步新版 Play 离线缓存并补全权限与白名单..."));

        if (mounted) {
            setBadge("Google 服务运行正常", "#064E3B", "#10B981", "#6EE7B7", "#34D399");
            btnPrimary.setEnabled(true);
            btnPrimary.setText("打开 Google Play 商店");
            btnPrimary.setBackground(gradientCard("#059669", "#047857", "#34D399", 16));
            txtHint.setText("Play 商店若突然提示离线，点击左下角「仅放行网络」即可（不重载桌面）");
            btnPrimary.setOnClickListener(v -> {
                Intent it = getPackageManager().getLaunchIntentForPackage("com.android.vending");
                if (it != null) {
                    startActivity(it);
                } else {
                    appendLog("无法拉起 Google Play，请先点左下角【仅放行网络】检查");
                }
            });
        } else {
            setBadge("待恢复（开机后点一次即可）", "#17243D", "#3B82F6", "#93C5FD", "#60A5FA");
            btnPrimary.setEnabled(true);
            btnPrimary.setText("一键恢复 Google 服务");
            btnPrimary.setBackground(gradientCard("#2563EB", "#1D4ED8", "#60A5FA", 16));
            txtHint.setText("将进行 1 次提权并短暂重载桌面约 45 秒，完成后会自动弹回本页面");
            btnPrimary.setOnClickListener(v -> triggerAction("restore_full",
                    "开始恢复：GhostLock 提权 -> 挂载 -> 单次桌面重载（完成后将自动返回）..."));
        }
    }

    private void triggerAction(String action, String startMsg) {
        if (worker == null || busy) return;
        busy = true;
        btnPrimary.setEnabled(false);
        btnSecondary.setEnabled(false);
        btnTertiary.setEnabled(false);
        appendLog(startMsg);

        new Thread(() -> {
            try {
                String res = worker.runAction(action, getPackageCodePath());
                ui.post(() -> {
                    busy = false;
                    appendLog(res.trim());
                    if ("RESCAN_STARTED".equals(res.trim())) {
                        setBadge("框架重载与 Play 恢复中（完成后自动返回）", "#17243D", "#3B82F6", "#93C5FD", "#60A5FA");
                    } else {
                        refreshStatus();
                    }
                });
            } catch (Exception e) {
                ui.post(() -> {
                    busy = false;
                    appendLog("连接重置（若桌面正在重载属正常现象）: " + e.getMessage());
                    refreshStatus();
                });
            }
        }).start();
    }
}
