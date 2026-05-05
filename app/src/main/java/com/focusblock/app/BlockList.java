package com.focusblock.app;

import java.util.Locale;

final class BlockList {
    private static final String[] DOMAINS = {
            "instagram.com",
            "cdninstagram.com",
            "ig.me",
            "threads.net",
            "x.com",
            "twitter.com",
            "t.co",
            "twimg.com",
            "tweetdeck.com"
    };

    private BlockList() {
    }

    static boolean isBlockedHost(String value) {
        String host = normalizeHost(value);
        if (host.isEmpty()) {
            return false;
        }

        for (String domain : DOMAINS) {
            if (host.equals(domain) || host.endsWith("." + domain)) {
                return true;
            }
        }
        return false;
    }

    static String normalizeHost(String value) {
        if (value == null) {
            return "";
        }

        String text = value.trim().toLowerCase(Locale.US);
        if (text.isEmpty()) {
            return "";
        }

        text = text.replace("https://", "").replace("http://", "");
        int slash = text.indexOf('/');
        if (slash >= 0) {
            text = text.substring(0, slash);
        }
        int question = text.indexOf('?');
        if (question >= 0) {
            text = text.substring(0, question);
        }
        int hash = text.indexOf('#');
        if (hash >= 0) {
            text = text.substring(0, hash);
        }
        int port = text.indexOf(':');
        if (port >= 0) {
            text = text.substring(0, port);
        }
        while (text.startsWith(".")) {
            text = text.substring(1);
        }
        while (text.endsWith(".")) {
            text = text.substring(0, text.length() - 1);
        }
        return text;
    }
}
