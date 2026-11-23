package com.seohyun.smartglassstream;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class LauncherActivity extends Activity {
    private Class<?> pending;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(20, 20, 20, 20);
        TextView title = new TextView(this);
        title.setText("SmartGlass Stream\nChoose this device's role");
        title.setTextSize(20);
        layout.addView(title);
        Button sender = new Button(this);
        sender.setText("Glasses: start camera sender");
        sender.setOnClickListener(v -> launch(MainActivity.class));
        layout.addView(sender);
        Button receiver = new Button(this);
        receiver.setText("Phone: receive video");
        receiver.setOnClickListener(v -> launch(ReceiverActivity.class));
        layout.addView(receiver);
        Button assistant = new Button(this);
        assistant.setText("Paper Airplane Assistant (phone)");
        assistant.setOnClickListener(v -> launch(AssistantActivity.class));
        layout.addView(assistant);
        setContentView(layout);
        sender.requestFocus();
    }
    private void launch(Class<?> role) {
        pending = role;
        if (Build.VERSION.SDK_INT >= 37 &&
                checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.ACCESS_LOCAL_NETWORK"}, 20);
        } else startActivity(new Intent(this, role));
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == 20 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED && pending != null) {
            startActivity(new Intent(this, pending));
        } else android.widget.Toast.makeText(this, "Local network permission is required to stream.", android.widget.Toast.LENGTH_LONG).show();
    }
}
