/*package com.microsoft.root;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class Initialize {

    public String daemonEXE = "BKLKILL";
    public static String socket;
    private static final String TAG = "DAEMON_INIT";

    public Initialize(final Context context) {
        System.loadLibrary("BKLSEC");

        try {
            PackageManager pm = context.getPackageManager();
            Intent launchIntent = pm.getLaunchIntentForPackage("com.dts.freefiremax");
            if (launchIntent != null) {
                context.startActivity(launchIntent);
            } else {
                Log.e(TAG, "Game package not found!");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    SharedPreferences prefs = context.getSharedPreferences("BKL_PREFS", Context.MODE_PRIVATE);
                    int rootMethod = prefs.getInt("ROOT_METHOD_INDEX", 0);

                    String internalPath = context.getFilesDir().getPath();
                    String internalExec = internalPath + "/" + daemonEXE;
                    String finalExecPath = "/data/local/tmp/" + daemonEXE;

                    if (!CopyFromAssets(context, internalPath, daemonEXE)) {
                        Log.e(TAG, "Failed to copy daemon from assets");
                        return;
                    }

                    StringBuilder script = new StringBuilder();
                    script.append("killall -9 ").append(daemonEXE).append("\n");
                    script.append("sleep 0.2\n");

                    String[] selinuxRules = {
                            "allow su untrusted_app process ptrace",
                            "allow su untrusted_app_32 process ptrace",
                            "allow su untrusted_app_30 process ptrace",
                            "allow su untrusted_app_29 process ptrace",
                            "allow su priv_app process ptrace",
                            "allow su untrusted_app file { read write open getattr }",
                            "allow su untrusted_app_32 file { read write open getattr }",
                            "allow su untrusted_app_30 file { read write open getattr }",
                            "allow su priv_app file { read write open getattr }",
                            "allow su su file { execute execute_no_trans open read write }"
                    };

                    switch (rootMethod) {
                        case 0:
                            //Log.d(TAG, "Using method: Magisk/Delta/Alpha");
                            script.append("if command -v magiskpolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    magiskpolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("elif command -v supolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    supolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("else\n");
                            for (String rule : selinuxRules) {
                                script.append("    sepolicy-inject --live \"").append(rule).append("\" >/dev/null 2>&1\n");
                            }
                            script.append("fi\n");
                            script.append("setenforce 0\n");
                            break;

                        case 1:
                            //Log.d(TAG, "Using method: KernelSU/APatch");
                            for (String rule : selinuxRules) {
                                script.append("magiskpolicy --live \"").append(rule).append("\" >/dev/null 2>&1\n");
                                script.append("supolicy --live \"").append(rule).append("\" >/dev/null 2>&1\n");
                            }
                            script.append("if ! command -v magiskpolicy >/dev/null && ! command -v supolicy >/dev/null; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    sepolicy-inject --live \"").append(rule).append("\" >/dev/null 2>&1\n");
                            }
                            script.append("fi\n");
                            script.append("setenforce 0\n");
                            break;

                        case 2:
                        default:
                            //Log.d(TAG, "Using method: Emulator/Cloud");
                            script.append("if command -v magiskpolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    magiskpolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("elif command -v supolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    supolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("fi\n");
                            script.append("setenforce 0\n");
                            break;
                    }

                    script.append("cp ").append(internalExec).append(" ").append(finalExecPath).append("\n");
                    script.append("chmod 777 ").append(finalExecPath).append("\n");
                    socket = "su -c " + finalExecPath;
                    script.append("nohup ").append(finalExecPath).append(" > /dev/null 2>&1 &\n");
                    script.append("rm -f ").append(internalExec).append("\n");

                    java.lang.Process suProcess = Runtime.getRuntime().exec("su");
                    DataOutputStream os = new DataOutputStream(suProcess.getOutputStream());
                    os.writeBytes(script.toString());
                    os.writeBytes("exit\n");
                    os.flush();
                    suProcess.waitFor();
                    os.close();

                    Log.d(TAG, "Daemon started successfully.");

                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override
                        public void run() {
                            new Floater(context);
                        }
                    });

                } catch (Exception e) {
                    Log.e(TAG, "Error in background init: " + e.getMessage());
                    e.printStackTrace();
                }
            }
        }).start();
    }

    public static boolean CopyFromAssets(Context ctx, String outPath, String fileName) {
        File file = new File(outPath);
        if (!file.exists()) {
            file.mkdirs();
        }

        InputStream inputStream = null;
        FileOutputStream fileOutputStream = null;

        try {
            inputStream = ctx.getAssets().open(fileName);
            File outFile = new File(file, fileName);
            fileOutputStream = new FileOutputStream(outFile);

            byte[] buffer = new byte[4096];
            int byteRead;
            while ((byteRead = inputStream.read(buffer)) != -1) {
                fileOutputStream.write(buffer, 0, byteRead);
            }

            fileOutputStream.flush();
            return true;
        } catch (IOException e) {
            Log.e(TAG, "Copy Error: " + e.getMessage());
            return false;
        } finally {
            try {
                if (inputStream != null) inputStream.close();
                if (fileOutputStream != null) fileOutputStream.close();
            } catch (IOException e) {
                // Ignore
            }
        }
    }
}*/

package com.microsoft.xboxone.smartglass;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.SecureRandom;

public class Initialize {

    private static final String TAG = "DAEMON_INIT";
    public static native String getDaemonMemFdPath();

    static {
        System.loadLibrary("cnative");
    }

    public Initialize(final Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            Intent launchIntent = pm.getLaunchIntentForPackage("com.dts.freefiremax");
            if (launchIntent != null) {
                context.startActivity(launchIntent);
            } else {
                Log.e(TAG, "Game not found");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        prepareSocketAuth(context);

        Thread guard = new Thread(new Runnable() {
            @Override
            public void run() {
                hideRootFromGame();
            }
        });
        guard.setDaemon(true);
        guard.start();

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    SharedPreferences prefs = context.getSharedPreferences("BKL_PREFS", Context.MODE_PRIVATE);
                    int rootMethod = prefs.getInt("ROOT_METHOD_INDEX", 0);

                    String result = getDaemonMemFdPath();
                    if (result == null || result.isEmpty()) {
                        Log.e(TAG, "Failed memfd");
                        return;
                    }
                    String[] parts = result.split("\\|");
                    if (parts.length != 2) {
                        Log.e(TAG, "Invalid memfd: " + result);
                        return;
                    }
                    String daemonPath = parts[0];
                    String daemonName = parts[1];
                    String sockName = prefs.getString("SOCK_NAME", "");
                    String sockToken = prefs.getString("SOCK_TOKEN", "");
                    if (sockName.isEmpty() || sockToken.isEmpty()) {
                        Log.e(TAG, "Missing launch config");
                        return;
                    }
                    Log.d(TAG, "Dae path: " + daemonPath + ", name: " + daemonName);

                    StringBuilder script = new StringBuilder();
                    script.append("export BKL_SOCK='").append(sockName).append("'\n");
                    script.append("export BKL_TOKEN='").append(sockToken).append("'\n");
                    script.append("sleep 0.2\n");
                    String[] selinuxRules = {
                            "allow su untrusted_app process ptrace",
                            "allow su untrusted_app_32 process ptrace",
                            "allow su untrusted_app_30 process ptrace",
                            "allow su untrusted_app_29 process ptrace",
                            "allow su priv_app process ptrace",
                            "allow su untrusted_app file { read write open getattr }",
                            "allow su untrusted_app_32 file { read write open getattr }",
                            "allow su untrusted_app_30 file { read write open getattr }",
                            "allow su priv_app file { read write open getattr }",
                            "allow su su file { execute execute_no_trans open read write }"
                    };

                    /*switch (rootMethod) {
                        case 0: // Magisk/Delta/Alpha
                            script.append("if command -v magiskpolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    magiskpolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("elif command -v supolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    supolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("else\n");
                            for (String rule : selinuxRules) {
                                script.append("    sepolicy-inject --live \"").append(rule).append("\" >/dev/null 2>&1\n");
                            }
                            script.append("fi\n");
                            script.append("setenforce 0\n");
                            break;

                        case 1: // KernelSU/APatch
                            for (String rule : selinuxRules) {
                                script.append("magiskpolicy --live \"").append(rule).append("\" >/dev/null 2>&1\n");
                                script.append("supolicy --live \"").append(rule).append("\" >/dev/null 2>&1\n");
                            }
                            script.append("if ! command -v magiskpolicy >/dev/null && ! command -v supolicy >/dev/null; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    sepolicy-inject --live \"").append(rule).append("\" >/dev/null 2>&1\n");
                            }
                            script.append("fi\n");
                            script.append("setenforce 0\n");
                            break;

                        case 2: // Emulator/Cloud
                        default:
                            script.append("if command -v magiskpolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    magiskpolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("elif command -v supolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    supolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("fi\n");
                            script.append("setenforce 0\n");
                            break;
                    }*/
                    switch (rootMethod) {
                        case 0: // Magisk
                            script.append("if command -v magiskpolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    magiskpolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("elif command -v supolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    supolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("fi\n");
                            break;

                        case 1: // KernelSU/APatch
                            for (String rule : selinuxRules) {
                                script.append("if command -v magiskpolicy >/dev/null 2>&1; then\n");
                                script.append("    magiskpolicy --live \"").append(rule).append("\"\n");
                                script.append("elif command -v supolicy >/dev/null 2>&1; then\n");
                                script.append("    supolicy --live \"").append(rule).append("\"\n");
                                script.append("fi\n");
                            }
                            break;

                        case 2: // Emulator
                            script.append("if command -v magiskpolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    magiskpolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("elif command -v supolicy >/dev/null 2>&1; then\n");
                            for (String rule : selinuxRules) {
                                script.append("    supolicy --live \"").append(rule).append("\"\n");
                            }
                            script.append("fi\n");
                            break;
                        case 3:
                            LoginActivity.setKernelDriverMode(true);
                            break;
                        default:
                            LoginActivity.setKernelDriverMode(false);
                            break;
                    }

                    script.append("nohup ").append(daemonPath).append(" > /dev/null 2>&1 &\n");
                    Process suProcess = Runtime.getRuntime().exec("su");
                    DataOutputStream os = new DataOutputStream(suProcess.getOutputStream());
                    os.writeBytes(script.toString());
                    os.writeBytes("exit\n");
                    os.flush();
                    suProcess.waitFor();
                    os.close();

                    Log.d(TAG, "Daemon started : " + daemonName);

                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override
                        public void run() {
                            new Floater(context);
                        }
                    });

                } catch (Exception e) {
                    Log.e(TAG, "Error background init: " + e.getMessage());
                    e.printStackTrace();
                }
            }
        }).start();
    }

    // Per-launch socket name and shared token. The name has to look like a
    // normal Android component so /proc/net/unix does not stand out, and it is
    // regenerated every launch so nothing stable survives a restart.
    private static void prepareSocketAuth(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("BKL_PREFS", Context.MODE_PRIVATE);
        SecureRandom random = new SecureRandom();
        byte[] raw = new byte[16];
        random.nextBytes(raw);

        StringBuilder hex = new StringBuilder(32);
        for (byte b : raw) {
            hex.append(String.format("%02x", b));
        }

        String sockName = "com.google.android.gms.analytics." + hex.substring(0, 8);
        String sockToken = hex.toString();

        prefs.edit()
                .putString("SOCK_NAME", sockName)
                .putString("SOCK_TOKEN", sockToken)
                .apply();
    }

    // Hide the root environment from the game's own mount namespace. Paths are
    // shadowed only for that process, so the rest of the system is untouched.
    private static void hideRootFromGame() {
        StringBuilder s = new StringBuilder();
        s.append("exec >/dev/null 2>&1\n");

        // Global props are cheap and can be corrected before the game reads them.
        s.append("if command -v resetprop >/dev/null 2>&1; then\n");
        s.append("  resetprop -n ro.debuggable 0\n");
        s.append("  resetprop -n ro.secure 1\n");
        s.append("  resetprop -n ro.build.type user\n");
        s.append("  resetprop -n ro.build.tags release-keys\n");
        s.append("fi\n");

        s.append("PID=\"\"\n");
        s.append("i=0\n");
        s.append("while [ $i -lt 80 ]; do\n");
        s.append("  PID=$(pidof com.dts.freefiremax 2>/dev/null | cut -d' ' -f1)\n");
        s.append("  [ -n \"$PID\" ] && break\n");
        s.append("  sleep 0.25\n");
        s.append("  i=$((i+1))\n");
        s.append("done\n");
        s.append("[ -z \"$PID\" ] && exit 0\n");
        s.append("if command -v nsenter >/dev/null 2>&1; then\n");

        s.append("  HIDE='");
        s.append("for m in /sbin/.magisk /debug_ramdisk /data/adb/magisk /data/adb/modules /data/adb/ksu /data/adb/ap; do umount -l \"$m\"; done; ");
        s.append("for d in /data/adb /data/adb/magisk /data/adb/modules /data/adb/ksu /data/adb/ap /debug_ramdisk /sbin/.magisk; do [ -d \"$d\" ] && mount -t tmpfs -o size=0,mode=000 tmpfs \"$d\"; done; ");
        s.append("for f in /system/bin/su /system/xbin/su /sbin/su /sbin/magisk /system/sbin/su /vendor/bin/su; do [ -e \"$f\" ] && mount --bind /dev/null \"$f\"; done; ");
        s.append("[ -e /system/bin/su ] && mount --bind /dev/null \"$(readlink -f /system/bin/su)\"; true");
        s.append("'\n");

        s.append("  if ! nsenter -t $PID -m sh -c \"$HIDE\" >/dev/null 2>&1; then\n");
        s.append("    setenforce 0\n");
        s.append("    nsenter -t $PID -m sh -c \"$HIDE\" >/dev/null 2>&1\n");
        s.append("    setenforce 1\n");
        s.append("  fi\n");
        s.append("fi\n");

        runSu(s.toString());
    }

    private static void runSu(String script) {
        try {
            Process process = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(process.getOutputStream());
            os.writeBytes(script);
            os.writeBytes("exit\n");
            os.flush();
            process.waitFor();
            os.close();
        } catch (Exception e) {
            Log.e(TAG, "root guard error: " + e.getMessage());
        }
    }
}
