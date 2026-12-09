package com.reawork.tftpatcher;

public final class StartupNoticeSelfTest {
    private static int assertions;

    public static void main(String[] args) throws Exception {
        VersionChecker.UpdateInfo sameVersion = VersionChecker.parse(
                "{\"versionCode\":72,\"fd\":true,\"fdTitle\":\"寻犬\",\"fdContent\":\"黑色泰迪\",\"fdContact\":\"test\"}", 72);
        require(!sameVersion.updateAvailable, "same version does not trigger update");
        require(sameVersion.startupNotice.enabled, "same version still displays notice");
        require("寻犬".equals(sameVersion.startupNotice.title), "notice title preserved");
        require("test".equals(sameVersion.startupNotice.contact), "notice contact preserved");
        require(!VersionChecker.parse("{\"fd\":false,\"fdContent\":\"test\"}", 72).startupNotice.enabled, "false disables notice");
        require(!VersionChecker.parse("{\"fd\":\"true\",\"fdContent\":\"test\"}", 72).startupNotice.enabled, "string does not enable notice");
        require(!VersionChecker.parse("{\"fd\":true}", 72).startupNotice.enabled, "empty notice is ignored");
        require(!VersionChecker.parse("{}", 72).startupNotice.enabled, "missing fd does not enable notice");
        VersionChecker.UpdateInfo newer = VersionChecker.parse("{\"versionCode\":73,\"downloadUrl\":\"https://github.com/example\"}", 72);
        require(newer.updateAvailable && !newer.force, "normal update unchanged");
        require(VersionChecker.parse("{\"versionCode\":73,\"minSupportedVersionCode\":73}", 72).force, "minimum version forces update");
        require(VersionChecker.normalizeDownloadUrl("javascript:alert(1)").isEmpty(), "non-https download rejected");
        require(StartupNotice.secondsRemaining(6000, 1000) == 5, "initial lock is five seconds");
        require(StartupNotice.secondsRemaining(6000, 5999) == 1, "cannot unlock early");
        require(StartupNotice.secondsRemaining(6000, 6000) == 0, "unlocks at deadline");
        require(StartupNotice.secondsRemaining(6000, 8000) == 0, "expired deadline remains unlocked");
        long restoredDeadline = 6000;
        require(StartupNotice.secondsRemaining(restoredDeadline, 3500) == 3, "recreated dialog preserves remaining deadline");
        StartupNotice notice = new StartupNotice(true, " title ", " body ", " contact ");
        require("title\nbody\ncontact".equals(notice.identity()), "identity tracks normalized notice content");
        require(!notice.identity().equals(new StartupNotice(true, "title", "changed", "contact").identity()), "changed notice gets new identity");
        require(new StartupNotice(true, "t", "x".repeat(7000), "").content.length() == 6000, "content size is bounded");
        System.out.println("StartupNoticeSelfTest PASS (" + assertions + " assertions)");
    }

    private static void require(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }
}
