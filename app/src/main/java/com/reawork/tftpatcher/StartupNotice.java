package com.reawork.tftpatcher;

/** Server-controlled startup notice, independent of whether an app update exists. */
final class StartupNotice {
    static final long LOCK_DURATION_MS = 5000L;
    static final StartupNotice NONE = new StartupNotice(false, "", "", "");
    final boolean enabled;
    final String title;
    final String content;
    final String contact;

    StartupNotice(boolean enabled, String title, String content, String contact) {
        this.title = clean(title, 160);
        this.content = clean(content, 6000);
        this.contact = clean(contact, 300);
        this.enabled = enabled && !this.content.isEmpty();
    }

    String identity() {
        return title + '\n' + content + '\n' + contact;
    }

    private static String clean(String value, int maxLength) {
        String result = value == null ? "" : value.trim();
        return result.length() > maxLength ? result.substring(0, maxLength) : result;
    }

    static long secondsRemaining(long deadline, long now) {
        long remaining = Math.max(0L, deadline - now);
        return (remaining + 999L) / 1000L;
    }
}
