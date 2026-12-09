package com.reawork.tftpatcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

final class VersionChecker {
    static final String VERSION_URL =
            "https://gitee.com/EVWD1337/NinebotDebug/raw/master/version.json";

    private static final int CONNECT_TIMEOUT_MS = 2500;
    private static final int READ_TIMEOUT_MS = 2500;
    private static final int MAX_JSON_BYTES = 64 * 1024;
    private static final String CACHE_PREFS = "startup_remote_config";
    private static final String CACHE_JSON = "json";
    private static final String CACHE_TIME = "saved_at";
    private static final long CACHE_MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L;

    interface Callback {
        void onResult(UpdateInfo info);
    }

    static final class UpdateInfo {
        final boolean updateAvailable;
        final boolean force;
        final int remoteVersionCode;
        final String remoteVersionName;
        final String releaseNotes;
        final String downloadUrl;
        final StartupNotice startupNotice;

        UpdateInfo(
                boolean updateAvailable,
                boolean force,
                int remoteVersionCode,
                String remoteVersionName,
                String releaseNotes,
                String downloadUrl,
                StartupNotice startupNotice
        ) {
            this.updateAvailable = updateAvailable;
            this.force = force;
            this.remoteVersionCode = remoteVersionCode;
            this.remoteVersionName = remoteVersionName;
            this.releaseNotes = releaseNotes;
            this.downloadUrl = downloadUrl;
            this.startupNotice = startupNotice;
        }
    }

    private VersionChecker() {
    }

    static void check(Context context, Callback callback) {
        Context appContext = context.getApplicationContext();
        Handler mainHandler = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            UpdateInfo result = null;
            try {
                result = fetch(appContext);
            } catch (Throwable ignored) {
                // Version checks must never block or break the main application.
            }
            if (result == null) result = cachedInfo(appContext);
            UpdateInfo finalResult = result;
            mainHandler.post(() -> callback.onResult(finalResult));
        }, "gitee-version-check").start();
    }

    private static UpdateInfo fetch(Context context) throws Exception {
        int currentVersionCode = currentVersionCode(context);
        HttpURLConnection connection = (HttpURLConnection) new URL(VERSION_URL).openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("User-Agent", "NinebotDebug-VersionCheck");

        int responseCode;
        try {
            responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                return null;
            }
            try (InputStream input = connection.getInputStream()) {
                byte[] body = readLimited(input, MAX_JSON_BYTES);
                String document = new String(body, StandardCharsets.UTF_8);
                UpdateInfo info = parse(document, currentVersionCode);
                context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE).edit()
                        .putString(CACHE_JSON, document)
                        .putLong(CACHE_TIME, System.currentTimeMillis())
                        .apply();
                return info;
            }
        } finally {
            connection.disconnect();
        }
    }

    static UpdateInfo parse(String document, int currentVersionCode) throws Exception {
        JSONObject json = new JSONObject(document);
        int remoteCode = json.optInt("versionCode", 0);
        int minimumCode = json.optInt("minSupportedVersionCode", 0);
        boolean newer = remoteCode > currentVersionCode;
        boolean force = minimumCode > currentVersionCode;
        String notes = json.optString("releaseNotes", "发现新版本。");
        if (notes.length() > 2000) notes = notes.substring(0, 2000);
        // A literal JSON boolean is required; strings such as "false" never enable a notice.
        StartupNotice notice = new StartupNotice(Boolean.TRUE.equals(json.opt("fd")),
                json.optString("fdTitle", "洪山区寻犬启事"),
                json.optString("fdContent", ""),
                json.optString("fdContact", ""));
        return new UpdateInfo(newer || force, force, remoteCode,
                json.optString("versionName", String.valueOf(remoteCode)), notes,
                normalizeDownloadUrl(json.optString("downloadUrl", "")), notice);
    }

    static UpdateInfo cachedInfo(Context context) {
        try {
            SharedPreferences prefs = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE);
            long age = System.currentTimeMillis() - prefs.getLong(CACHE_TIME, 0L);
            if (age < 0L || age > CACHE_MAX_AGE_MS) return null;
            String document = prefs.getString(CACHE_JSON, "");
            if (document == null || document.isEmpty()) return null;
            return parse(document, currentVersionCode(context));
        } catch (Exception ignored) {
            return null;
        }
    }

    static String normalizeDownloadUrl(String value) {
        if (value == null) return "";
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 2048) return "";
        try {
            URI uri = new URI(normalized);
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || uri.getHost() == null || uri.getHost().isEmpty()
                    || uri.getRawUserInfo() != null) {
                return "";
            }
            return "https" + normalized.substring(normalized.indexOf(':'));
        } catch (URISyntaxException error) {
            return "";
        }
    }

    private static int currentVersionCode(Context context) throws Exception {
        PackageInfo info = context.getPackageManager().getPackageInfo(
                context.getPackageName(),
                0
        );
        if (Build.VERSION.SDK_INT >= 28) {
            return (int) info.getLongVersionCode();
        }
        return info.versionCode;
    }

    static String currentVersionName(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(
                    context.getPackageName(),
                    0
            );
            return info.versionName == null ? "未知" : info.versionName;
        } catch (Exception ignored) {
            return "未知";
        }
    }

    private static byte[] readLimited(InputStream input, int limit) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) >= 0) {
            total += read;
            if (total > limit) {
                throw new IllegalStateException("version.json is too large");
            }
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }
}
