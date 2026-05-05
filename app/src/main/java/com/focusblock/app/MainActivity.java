package com.focusblock.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int VPN_REQUEST = 10;
    static final String PREFS = "focusblock";
    static final String KEY_ENABLED = "enabled";

    private TextView status;
    private Button vpnButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 11);
        }
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    private void buildUi() {
        int pad = dp(22);
        ScrollView scrollView = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        scrollView.addView(root);

        TextView title = new TextView(this);
        title.setText("FocusBlock");
        title.setTextSize(30);
        title.setTextColor(0xff12332d);
        title.setGravity(Gravity.CENTER);
        root.addView(title, fullWidth());

        TextView subtitle = new TextView(this);
        subtitle.setText("Bloqueio simples para Instagram e X/Twitter no celular.");
        subtitle.setTextSize(16);
        subtitle.setTextColor(0xff41514d);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(8), 0, dp(20));
        root.addView(subtitle, fullWidth());

        status = new TextView(this);
        status.setTextSize(18);
        status.setTextColor(0xff12332d);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(12), 0, dp(12));
        root.addView(status, fullWidth());

        vpnButton = new Button(this);
        vpnButton.setAllCaps(false);
        vpnButton.setTextSize(17);
        vpnButton.setOnClickListener(v -> toggleVpn());
        root.addView(vpnButton, fullWidth());

        Button accessibility = new Button(this);
        accessibility.setAllCaps(false);
        accessibility.setText("Ativar bloqueio do Chrome");
        accessibility.setTextSize(17);
        accessibility.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            startActivity(intent);
            Toast.makeText(this, "Procure por FocusBlock Chrome Blocker e ative.", Toast.LENGTH_LONG).show();
        });
        LinearLayout.LayoutParams a11yParams = fullWidth();
        a11yParams.topMargin = dp(10);
        root.addView(accessibility, a11yParams);

        TextView details = new TextView(this);
        details.setText("A VPN local bloqueia consultas DNS para Instagram e X. O bloqueio do Chrome é opcional e fecha o navegador quando uma URL bloqueada aparece na barra de endereço.");
        details.setTextSize(14);
        details.setTextColor(0xff596965);
        details.setPadding(0, dp(18), 0, 0);
        root.addView(details, fullWidth());

        setContentView(scrollView);
    }

    private void toggleVpn() {
        if (isEnabled()) {
            setEnabled(false);
            startService(new Intent(this, BlockVpnService.class).setAction(BlockVpnService.ACTION_STOP));
            updateStatus();
            return;
        }

        Intent prepare = VpnService.prepare(this);
        if (prepare != null) {
            startActivityForResult(prepare, VPN_REQUEST);
        } else {
            startBlocking();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == VPN_REQUEST && resultCode == RESULT_OK) {
            startBlocking();
        }
    }

    private void startBlocking() {
        setEnabled(true);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(new Intent(this, BlockVpnService.class).setAction(BlockVpnService.ACTION_START));
        } else {
            startService(new Intent(this, BlockVpnService.class).setAction(BlockVpnService.ACTION_START));
        }
        updateStatus();
    }

    private void updateStatus() {
        boolean enabled = isEnabled();
        status.setText(enabled ? "Bloqueio VPN ativo" : "Bloqueio VPN desligado");
        vpnButton.setText(enabled ? "Desativar bloqueio VPN" : "Ativar bloqueio VPN");
    }

    private boolean isEnabled() {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_ENABLED, false);
    }

    private void setEnabled(boolean enabled) {
        SharedPreferences.Editor editor = getSharedPreferences(PREFS, MODE_PRIVATE).edit();
        editor.putBoolean(KEY_ENABLED, enabled);
        editor.apply();
    }

    private LinearLayout.LayoutParams fullWidth() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
