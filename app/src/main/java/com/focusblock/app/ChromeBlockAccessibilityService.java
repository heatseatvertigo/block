package com.focusblock.app;

import android.accessibilityservice.AccessibilityService;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

import java.util.List;

public class ChromeBlockAccessibilityService extends AccessibilityService {
    private static final String[] URL_NODE_IDS = {
            "com.android.chrome:id/url_bar",
            "com.chrome.beta:id/url_bar",
            "com.chrome.dev:id/url_bar",
            "com.chrome.canary:id/url_bar",
            "com.android.chrome:id/search_box_text"
    };

    private long lastBlockTime;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            return;
        }

        try {
            String url = findChromeUrl(root);
            if (BlockList.isBlockedHost(url)) {
                blockNow();
            }
        } finally {
            root.recycle();
        }
    }

    @Override
    public void onInterrupt() {
    }

    private String findChromeUrl(AccessibilityNodeInfo root) {
        for (String id : URL_NODE_IDS) {
            List<AccessibilityNodeInfo> nodes = root.findAccessibilityNodeInfosByViewId(id);
            for (AccessibilityNodeInfo node : nodes) {
                CharSequence text = node.getText();
                node.recycle();
                if (text != null && text.length() > 0) {
                    return text.toString();
                }
            }
        }
        return "";
    }

    private void blockNow() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastBlockTime < 1500) {
            return;
        }
        lastBlockTime = now;
        performGlobalAction(GLOBAL_ACTION_HOME);
        Toast.makeText(this, "FocusBlock bloqueou esse site.", Toast.LENGTH_SHORT).show();
    }
}
