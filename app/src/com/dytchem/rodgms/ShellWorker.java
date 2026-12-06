package com.dytchem.rodgms;

import android.content.Context;
import android.os.RemoteException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Shizuku UserService executing inside uid=2000 (shell).
 * Syncs helper payloads from the APK assets, manages cached Play Store split APKs,
 * triggers GhostLock (127.0.0.1:34567), bind-mounts gms_sys, and launches post_rescan.sh.
 */
public class ShellWorker extends IShellWorker.Stub {
    private static final String TMP_DIR = "/data/local/tmp";
    private static final String GMS_SYS = TMP_DIR + "/gms_sys";
    private static final String VENDING_CACHE = GMS_SYS + "/vending_update";
    private static final String LOCK_DIR = TMP_DIR + "/gms_restore.lock";
    private static final String STATE_FILE = TMP_DIR + "/gms_restore.state";
    private static final String POST_LOG = TMP_DIR + "/post_rescan.log";
    private static final String GL_BIN = TMP_DIR + "/gl_sdy";
    private static final int GL_PORT = 34567;

    private static final String[] BUNDLED_ASSETS = new String[]{
            "suid",
            "network-control.dex",
            "unblock_gms.sh",
            "grant_perms_shell.sh",
            "post_rescan.sh",
            "gl_sdy"
    };

    public ShellWorker() {
    }

    public ShellWorker(Context context) {
    }

    @Override
    public void destroy() throws RemoteException {
        System.exit(0);
    }

    private static String execShell(String cmd) {
        StringBuilder sb = new StringBuilder();
        try {
            Process p = new ProcessBuilder("/system/bin/sh", "-c", cmd)
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
            p.waitFor();
        } catch (Exception e) {
            sb.append("ERR: ").append(e.getMessage()).append('\n');
        }
        return sb.toString();
    }

    private static boolean isPortOpen(int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", port), 800);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String sendRootCommand(String cmd, int timeoutMs) throws Exception {
        StringBuilder out = new StringBuilder();
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", GL_PORT), 3000);
            s.setSoTimeout(timeoutMs);
            OutputStream os = s.getOutputStream();
            String payload = cmd + "\necho __ROOT_CMD_END__\nexit\n";
            os.write(payload.getBytes(StandardCharsets.UTF_8));
            os.flush();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.contains("__ROOT_CMD_END__")) {
                        break;
                    }
                    if (line.startsWith("sh: can't find tty fd")
                            || line.startsWith("sh: warning: won't have full job control")) {
                        continue;
                    }
                    line = line.replaceFirst("^(?:[0-9]+\\|)?:/[^#]*#\\s*", "");
                    if (line.trim().isEmpty()) {
                        continue;
                    }
                    out.append(line).append('\n');
                }
            }
        }
        return out.toString();
    }

    private static void deployAssetsFromApk(String apkPath) throws Exception {
        if (apkPath == null || apkPath.isEmpty()) return;
        File apk = new File(apkPath);
        if (!apk.exists()) return;
        try (ZipFile zip = new ZipFile(apk)) {
            for (String name : BUNDLED_ASSETS) {
                ZipEntry entry = zip.getEntry("assets/" + name);
                if (entry == null) continue;
                File outFile = new File(TMP_DIR, name);
                try (InputStream is = zip.getInputStream(entry);
                     FileOutputStream fos = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = is.read(buf)) > 0) {
                        fos.write(buf, 0, n);
                    }
                }
                execShell("chmod 755 '" + outFile.getAbsolutePath() + "'");
            }
        }
    }

    private static String snapshotVendingUpdate() {
        String dump = execShell("dumpsys package com.android.vending 2>/dev/null");
        String codePath = "";
        String versionCode = "";
        for (String line : dump.split("\n")) {
            String t = line.trim();
            if (codePath.isEmpty() && t.startsWith("codePath=/data/app/")) {
                codePath = t.substring("codePath=".length()).trim();
            } else if (!codePath.isEmpty() && t.startsWith("versionCode=")) {
                int sp = t.indexOf(' ');
                String vc = sp > 0 ? t.substring("versionCode=".length(), sp) : t.substring("versionCode=".length());
                versionCode = vc.replaceAll("[^0-9]", "");
                break;
            }
        }
        if (codePath.isEmpty() || versionCode.isEmpty()) {
            return "NO_DATA_APP_UPDATE";
        }
        String rawCached = execShell("cat '" + VENDING_CACHE + "/.version' 2>/dev/null").trim();
        String curCached = rawCached.replaceAll("[^0-9]", "");
        String baseExists = execShell("test -s '" + VENDING_CACHE + "/base.apk' && echo OK").trim();
        if (versionCode.equals(curCached) && "OK".equals(baseExists)) {
            if (!versionCode.equals(rawCached)) {
                execShell("printf '%s\\n' '" + versionCode + "' > '" + VENDING_CACHE + "/.version' && chmod 644 '" + VENDING_CACHE + "/.version'");
            }
            return "CACHE_CURRENT (" + versionCode + ")";
        }
        String tmpStage = VENDING_CACHE + ".tmp";
        String res = execShell(
                "rm -rf '" + tmpStage + "' && mkdir -p '" + tmpStage + "' && " +
                        "cp -f '" + codePath + "'/*.apk '" + tmpStage + "/' && " +
                        "test -s '" + tmpStage + "/base.apk' && " +
                        "chmod 644 '" + tmpStage + "'/*.apk && " +
                        "printf '%s\\n' '" + versionCode + "' > '" + tmpStage + "/.version' && " +
                        "chmod 644 '" + tmpStage + "/.version' && " +
                        "rm -rf '" + VENDING_CACHE + "' && mv '" + tmpStage + "' '" + VENDING_CACHE + "' && " +
                        "echo SNAPSHOT_OK");
        return res.contains("SNAPSHOT_OK") ? "SNAPSHOT_OK (" + versionCode + ")" : "SNAPSHOT_ERR: " + res.trim();
    }

    private static boolean acquireLock() {
        String r = execShell(
                "if mkdir '" + LOCK_DIR + "' 2>/dev/null; then " +
                        "date +%s > '" + LOCK_DIR + "/ts'; echo LOCKED; " +
                "else " +
                        "ts=$(cat '" + LOCK_DIR + "/ts' 2>/dev/null || echo 0); " +
                        "now=$(date +%s 2>/dev/null || echo 0); " +
                        "if [ $((now - ts)) -gt 180 ]; then " +
                                "rm -rf '" + LOCK_DIR + "' && mkdir '" + LOCK_DIR + "' && " +
                                "date +%s > '" + LOCK_DIR + "/ts' && echo LOCKED; " +
                        "else echo BUSY; fi; " +
                "fi").trim();
        return r.contains("LOCKED");
    }

    private static void releaseLock() {
        execShell("rm -rf '" + LOCK_DIR + "'");
    }

    private static void writeState(String state) {
        execShell("printf 'STATE=%s\\nUPDATED=%s\\n' '" + state + "' \"$(date +%s)\" > '" + STATE_FILE + "' && chmod 644 '" + STATE_FILE + "'");
    }

    private static boolean isGmsSystemMounted() {
        String r = execShell("test -f /system/priv-app/PrebuiltGmsCore/PrebuiltGmsCore.apk && pm list packages -s | grep -q '^package:com\\.google\\.android\\.gms$' && echo MOUNTED").trim();
        return r.contains("MOUNTED");
    }

    private static String parseVersion(String pkg) {
        String dump = execShell("dumpsys package '" + pkg + "' 2>/dev/null");
        for (String line : dump.split("\n")) {
            String t = line.trim();
            if (t.startsWith("versionName=")) {
                return t.substring("versionName=".length()).trim();
            }
        }
        return "";
    }

    private static boolean startGhostLockIfNeeded() throws Exception {
        if (isPortOpen(GL_PORT)) {
            return true;
        }
        File gl = new File(GL_BIN);
        if (!gl.exists() || gl.length() == 0) {
            throw new IllegalStateException("Missing " + GL_BIN);
        }
        execShell("cd '" + TMP_DIR + "' && export KSU_RUNDIR=/data/local/tmp/glrun_sdy && " +
                "export SLIDE_MCAST_SHIFT=15 && export SLIDE_MCAST_OPT=44 && " +
                "nohup '" + GL_BIN + "' </dev/null >'" + TMP_DIR + "/gl.log' 2>&1 &");
        for (int i = 0; i < 50; i++) {
            if (isPortOpen(GL_PORT)) {
                return true;
            }
            Thread.sleep(2000);
        }
        return false;
    }

    @Override
    public String getStatusJson(String apkPath) throws RemoteException {
        JSONObject j = new JSONObject();
        try {
            boolean mounted = isGmsSystemMounted();
            if (mounted) {
                // Auto-snapshot any newer Play Store /data/app splits so future reboots stay up to date
                snapshotVendingUpdate();
            }
            j.put("gmsMounted", mounted);
            j.put("gmsVersion", parseVersion("com.google.android.gms"));
            j.put("vendingVersion", parseVersion("com.android.vending"));
            j.put("vendingCachedVersion", execShell("cat '" + VENDING_CACHE + "/.version' 2>/dev/null").replaceAll("[^0-9]", ""));
            j.put("vendingCacheCount", execShell("ls -1 '" + VENDING_CACHE + "'/*.apk 2>/dev/null | wc -l").trim());
            j.put("glReady", new File(GL_BIN).canExecute());
            j.put("gmsSysReady", new File(GMS_SYS + "/priv-app/PrebuiltGmsCore/PrebuiltGmsCore.apk").isFile());
            j.put("rootPortOpen", isPortOpen(GL_PORT));
            j.put("restoreState", execShell("awk -F= '/^STATE=/{print $2; exit}' '" + STATE_FILE + "' 2>/dev/null").trim());
            String wl = execShell("dumpsys deviceidle whitelist | grep -E 'com\\.android\\.vending|com\\.google\\.android\\.gms'");
            j.put("whitelisted", wl.contains("com.android.vending") && wl.contains("com.google.android.gms"));
            String lockBusy = execShell("if [ -d '" + LOCK_DIR + "' ]; then ts=$(cat '" + LOCK_DIR + "/ts' 2>/dev/null || echo 0); now=$(date +%s); [ $((now - ts)) -lt 180 ] && echo 1 || echo 0; else echo 0; fi").trim();
            j.put("lockActive", "1".equals(lockBusy));
            j.put("postLogTail", execShell("tail -n 20 '" + POST_LOG + "' 2>/dev/null"));
            j.put("kernel", execShell("uname -r").trim());
            j.put("model", execShell("getprop ro.product.model").trim());
        } catch (Exception e) {
            try {
                j.put("error", e.getMessage());
            } catch (Exception ignored) {
            }
        }
        return j.toString();
    }

    @Override
    public String runAction(String action, String apkPath) throws RemoteException {
        try {
            if ("snapshot_vending".equals(action)) {
                deployAssetsFromApk(apkPath);
                return snapshotVendingUpdate();
            }
            if ("grant_perms".equals(action)) {
                deployAssetsFromApk(apkPath);
                String snap = snapshotVendingUpdate();
                String g = execShell("sh '" + TMP_DIR + "/grant_perms_shell.sh'");
                return "SNAPSHOT: " + snap + "\n" + g;
            }
            if ("unblock_only".equals(action)) {
                if (!acquireLock()) {
                    return "BUSY: 已有恢复任务正在运行，请稍候";
                }
                try {
                    deployAssetsFromApk(apkPath);
                    writeState("UNBLOCKING");
                    if (!startGhostLockIfNeeded()) {
                        return "ERR: GhostLock 提权超时，请检查 /data/local/tmp/gl.log";
                    }
                    StringBuilder log = new StringBuilder();
                    log.append(sendRootCommand("sh '" + TMP_DIR + "/unblock_gms.sh'", 30000));
                    log.append(execShell("sh '" + TMP_DIR + "/grant_perms_shell.sh'"));
                    log.append(sendRootCommand(
                            "iptables -C INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null || " +
                            "iptables -I INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null; " +
                            "ip6tables -C INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null || " +
                            "ip6tables -I INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null; echo FW_OK", 10000));
                    writeState("DONE");
                    return "UNBLOCK_OK\n" + log;
                } finally {
                    releaseLock();
                }
            }
            if ("restore_full".equals(action)) {
                if (isGmsSystemMounted()) {
                    return "ALREADY_MOUNTED";
                }
                if (!acquireLock()) {
                    return "BUSY: 已有恢复任务正在运行，请稍候";
                }
                try {
                    deployAssetsFromApk(apkPath);
                    writeState("EXPLOIT");
                    if (!new File(GMS_SYS + "/priv-app/PrebuiltGmsCore/PrebuiltGmsCore.apk").isFile()) {
                        releaseLock();
                        return "ERR: 缺少 /data/local/tmp/gms_sys，请先按仓库说明完成初次部署";
                    }
                    if (!startGhostLockIfNeeded()) {
                        releaseLock();
                        return "ERR: GhostLock 提权超时，请检查 /data/local/tmp/gl.log";
                    }
                    writeState("MOUNTING");
                    String m = sendRootCommand(
                            "mount --bind '" + GMS_SYS + "/priv-app' /system/priv-app 2>/dev/null || true; " +
                            "mount --bind '" + GMS_SYS + "/permissions' /system/etc/permissions 2>/dev/null || true; " +
                            "echo MOUNT_OK", 15000);
                    if (!m.contains("MOUNT_OK")) {
                        releaseLock();
                        return "ERR: 挂载失败: " + m;
                    }
                    writeState("RESCANNING");
                    sendRootCommand(
                            "rm -f '" + POST_LOG + "'; " +
                            "setsid /system/bin/sh '" + TMP_DIR + "/post_rescan.sh' 'com.dytchem.rodgms/.MainActivity' </dev/null >/dev/null 2>&1 &",
                            10000);
                    return "RESCAN_STARTED";
                } catch (Exception e) {
                    releaseLock();
                    return "ERR: " + e.getMessage();
                }
            }
            return "ERR: Unknown action " + action;
        } catch (Exception e) {
            return "ERR: " + e.getMessage();
        }
    }
}
