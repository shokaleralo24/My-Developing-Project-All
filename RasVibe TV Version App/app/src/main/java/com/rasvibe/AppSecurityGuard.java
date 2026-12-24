package com.rasvibe;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.graphics.Color;
import android.os.Build;
import android.os.Debug;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Anti-Tamper, Anti-Clone & Anti-Hooking Security Guard for RasVibe.
 *
 * 1. Verifies authentic package name and official Kodular release keystore SHA-256 fingerprint.
 * 2. Detects Frida dynamic instrumentation and Xposed hooking agents in memory maps (/proc/self/maps).
 * 3. Detects active debugging sessions.
 *
 * If any tamper, clone, or dynamic hooking is detected, clears the UI with a blank white screen
 * and terminates the process immediately.
 */
public final class AppSecurityGuard {

    private static final String TAG = "RasVibe_Sec";
    private static final String EXPECTED_PACKAGE = "com.rasvibe";

    // Obfuscated SHA-256 fingerprint of the authentic Kodular release certificate
    private static final byte XOR_MASK = 0x5E;
    private static final byte[] ENCRYPTED_CERT_HASH = new byte[] {
            (byte)52, (byte)59, (byte)15, (byte)(154-256), (byte)(215-256), (byte)107, (byte)(193-256), (byte)118,
            (byte)(172-256), (byte)108, (byte)(155-256), (byte)(130-256), (byte)15, (byte)112, (byte)(145-256), (byte)(157-256),
            (byte)30, (byte)101, (byte)(164-256), (byte)89, (byte)(226-256), (byte)43, (byte)(135-256), (byte)(155-256),
            (byte)33, (byte)108, (byte)16, (byte)54, (byte)86, (byte)(232-256), (byte)111, (byte)(170-256)
    };

    private AppSecurityGuard() {}

    /**
     * Verifies that the running app is authentic, unmodified, un-cloned, and un-hooked.
     * If tamper, clone, or hook is detected, displays a blank white screen and terminates.
     */
    public static boolean checkIntegrity(Activity activity) {
        if (activity == null) return false;

        boolean isAuthentic = isPackageValid(activity) && isCertificateValid(activity);
        if (!isAuthentic || isHookingDetected()) {
            triggerTamperAction(activity);
            return false;
        }
        return true;
    }

    private static boolean isPackageValid(Context context) {
        try {
            String pkg = context.getPackageName();
            return EXPECTED_PACKAGE.equals(pkg);
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean isCertificateValid(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            String packageName = context.getPackageName();

            Signature[] signatures = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageInfo pi = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES);
                SigningInfo si = pi.signingInfo;
                if (si != null) {
                    signatures = si.getApkContentsSigners();
                    if (signatures == null || signatures.length == 0) {
                        signatures = si.getSigningCertificateHistory();
                    }
                }
            } else {
                PackageInfo pi = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES);
                signatures = pi.signatures;
            }

            if (signatures == null || signatures.length == 0) {
                return false;
            }

            byte[] expectedHash = new byte[ENCRYPTED_CERT_HASH.length];
            for (int i = 0; i < ENCRYPTED_CERT_HASH.length; i++) {
                expectedHash[i] = (byte) (ENCRYPTED_CERT_HASH[i] ^ XOR_MASK);
            }

            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (Signature sig : signatures) {
                byte[] currentHash = md.digest(sig.toByteArray());
                if (Arrays.equals(expectedHash, currentHash)) {
                    return true;
                }
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Checks for dynamic instrumentation (Frida, Xposed, Substrate) and debuggers.
     */
    private static boolean isHookingDetected() {
        try {
            // 1. Debugger connected
            if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
                return true;
            }

            // 2. Scan /proc/self/maps for injected frida / xposed / substrate libraries
            File mapsFile = new File("/proc/self/maps");
            if (mapsFile.exists() && mapsFile.canRead()) {
                try (BufferedReader reader = new BufferedReader(new FileReader(mapsFile))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String lower = line.toLowerCase();
                        if (lower.contains("frida-agent") || lower.contains("frida-gadget")
                                || lower.contains("libfrida") || lower.contains("xposedbridge")
                                || lower.contains("substrate") || lower.contains("edxposed")
                                || lower.contains("lsposed")) {
                            return true;
                        }
                    }
                }
            }

            // 3. Check for Xposed / Frida classes loaded in ClassLoader
            try {
                ClassLoader cl = AppSecurityGuard.class.getClassLoader();
                if (cl != null) {
                    Class.forName("de.robv.android.xposed.XposedBridge", false, cl);
                    return true;
                }
            } catch (ClassNotFoundException ignored) {}

            try {
                ClassLoader cl = AppSecurityGuard.class.getClassLoader();
                if (cl != null) {
                    Class.forName("com.android.reverse.apimonitor.Hook", false, cl);
                    return true;
                }
            } catch (ClassNotFoundException ignored) {}
        } catch (Throwable ignored) {}
        return false;
    }

    /**
     * Triggered when someone edits, decompiles, clones, re-signs, or hooks the APK.
     * Renders a blank white page and crashes / terminates the application.
     */
    private static void triggerTamperAction(Activity activity) {
        try {
            activity.runOnUiThread(() -> {
                try {
                    View blank = new View(activity);
                    blank.setBackgroundColor(Color.WHITE);
                    activity.setContentView(blank);
                } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                activity.finishAffinity();
            } catch (Throwable ignored) {}
            try {
                android.os.Process.killProcess(android.os.Process.myPid());
            } catch (Throwable ignored) {}
            System.exit(0);
        }, 300);
    }
}
