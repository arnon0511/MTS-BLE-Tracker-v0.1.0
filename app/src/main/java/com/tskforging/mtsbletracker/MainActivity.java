package com.tskforging.mtsbletracker;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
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

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_PERMISSIONS = 1001;
    private static final String TARGET_PREFIX = "MTS-TAG-";

    private BluetoothAdapter bluetoothAdapter;
    private BluetoothLeScanner bleScanner;

    private TextView scanStateText;
    private TextView tagNameText;
    private TextView rssiText;
    private TextView avgText;
    private TextView signalText;
    private TextView lastSeenText;
    private TextView hintText;
    private Button startButton;
    private Button stopButton;

    private boolean scanning = false;
    private final ArrayDeque<Integer> rssiWindow = new ArrayDeque<>();
    private static final int WINDOW_SIZE = 10;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        BluetoothManager manager = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        bluetoothAdapter = manager != null ? manager.getAdapter() : null;

        buildUi();
        updateButtons();

        startButton.setOnClickListener(v -> ensurePermissionsThenScan());
        stopButton.setOnClickListener(v -> stopScan());

        if (bluetoothAdapter == null) {
            scanStateText.setText("อุปกรณ์นี้ไม่รองรับ Bluetooth");
            startButton.setEnabled(false);
        } else if (!bluetoothAdapter.isEnabled()) {
            scanStateText.setText("กรุณาเปิด Bluetooth ก่อนเริ่มทดสอบ");
        } else {
            scanStateText.setText("พร้อมทดสอบ");
        }
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        scroll.addView(root);

        TextView title = text("MTS BLE Tracker", 28, true);
        root.addView(title);

        TextView subtitle = text("ทดสอบรับสัญญาณจาก ESP32  •  MTS-TAG-001", 16, false);
        subtitle.setPadding(0, dp(4), 0, dp(18));
        root.addView(subtitle);

        scanStateText = text("กำลังตรวจสอบ...", 17, true);
        scanStateText.setPadding(dp(14), dp(12), dp(14), dp(12));
        scanStateText.setBackgroundColor(Color.rgb(245, 245, 245));
        root.addView(scanStateText, fullWidth());

        LinearLayout buttonRow = new LinearLayout(this);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setPadding(0, dp(16), 0, dp(18));

        startButton = new Button(this);
        startButton.setText("เริ่มค้นหา");
        stopButton = new Button(this);
        stopButton.setText("หยุด");

        buttonRow.addView(startButton, weighted());
        buttonRow.addView(stopButton, weightedWithMargin());
        root.addView(buttonRow);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setBackgroundColor(Color.rgb(247, 249, 250));
        root.addView(card, fullWidth());

        TextView label = text("TAG ที่พบ", 14, false);
        card.addView(label);

        tagNameText = text("ยังไม่พบ MTS-TAG", 25, true);
        tagNameText.setPadding(0, dp(4), 0, dp(14));
        card.addView(tagNameText);

        rssiText = text("RSSI  -- dBm", 34, true);
        card.addView(rssiText);

        avgText = text("ค่าเฉลี่ย 10 ครั้ง: -- dBm", 17, false);
        avgText.setPadding(0, dp(8), 0, dp(6));
        card.addView(avgText);

        signalText = text("ระดับสัญญาณ: --", 20, true);
        card.addView(signalText);

        lastSeenText = text("พบล่าสุด: --", 15, false);
        lastSeenText.setPadding(0, dp(10), 0, 0);
        card.addView(lastSeenText);

        hintText = text(
                "วิธีทดสอบ\n" +
                "1) เปิด ESP32 ที่ลง BLE_Tag_Test_001.ino\n" +
                "2) กด “เริ่มค้นหา”\n" +
                "3) Android ควรพบ MTS-TAG-001\n" +
                "4) จดค่า RSSI ที่ระยะ 1, 3, 5 เมตร\n" +
                "5) จากนั้นลองวาง ESP32 ที่ Rack ชั้น 1 / 2 / 3\n\n" +
                "หมายเหตุ: รอบนี้ RSSI ใช้เปรียบเทียบความแรงสัญญาณเท่านั้น ยังไม่ถือเป็นระยะจริง",
                16, false
        );
        hintText.setPadding(0, dp(22), 0, 0);
        root.addView(hintText);

        setContentView(scroll);
    }

    private void ensurePermissionsThenScan() {
        if (bluetoothAdapter == null) return;

        if (!bluetoothAdapter.isEnabled()) {
            Toast.makeText(this, "กรุณาเปิด Bluetooth ก่อน", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!hasRequiredPermissions()) {
            requestRequiredPermissions();
            return;
        }

        startScan();
    }

    private boolean hasRequiredPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
                    && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                    && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        }
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestRequiredPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            requestPermissions(new String[]{
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.ACCESS_FINE_LOCATION
            }, REQ_PERMISSIONS);
        } else {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION
            }, REQ_PERMISSIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMISSIONS) {
            if (hasRequiredPermissions()) {
                startScan();
            } else {
                scanStateText.setText("ยังไม่ได้รับสิทธิ Bluetooth/ตำแหน่ง");
                Toast.makeText(this, "ต้องอนุญาต Nearby devices และ Location เพื่อทดสอบ RSSI", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void startScan() {
        if (scanning) return;

        try {
            bleScanner = bluetoothAdapter.getBluetoothLeScanner();
            if (bleScanner == null) {
                scanStateText.setText("เปิด BLE Scanner ไม่สำเร็จ");
                return;
            }

            rssiWindow.clear();

            ScanSettings settings = new ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .setReportDelay(0)
                    .build();

            bleScanner.startScan(null, settings, scanCallback);
            scanning = true;
            scanStateText.setText("กำลังค้นหา MTS-TAG-...");
            updateButtons();

        } catch (SecurityException e) {
            scanStateText.setText("ไม่มีสิทธิ Bluetooth: " + e.getMessage());
        }
    }

    private void stopScan() {
        if (!scanning) return;

        try {
            if (bleScanner != null) {
                bleScanner.stopScan(scanCallback);
            }
        } catch (SecurityException ignored) {
        }

        scanning = false;
        scanStateText.setText("หยุดค้นหาแล้ว");
        updateButtons();
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            handleResult(result);
        }

        @Override
        public void onBatchScanResults(java.util.List<ScanResult> results) {
            for (ScanResult result : results) {
                handleResult(result);
            }
        }

        @Override
        public void onScanFailed(int errorCode) {
            runOnUiThread(() -> {
                scanning = false;
                scanStateText.setText("Scan ไม่สำเร็จ: error " + errorCode);
                updateButtons();
            });
        }
    };

    private void handleResult(ScanResult result) {
        String name = null;

        try {
            if (result.getScanRecord() != null) {
                name = result.getScanRecord().getDeviceName();
            }
            if (name == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                name = result.getDevice().getName();
            }
        } catch (SecurityException ignored) {
        }

        if (name == null || !name.startsWith(TARGET_PREFIX)) {
            return;
        }

        final String tagName = name;
        final int rssi = result.getRssi();

        synchronized (rssiWindow) {
            rssiWindow.addLast(rssi);
            while (rssiWindow.size() > WINDOW_SIZE) {
                rssiWindow.removeFirst();
            }
        }

        int sum = 0;
        int count = 0;
        synchronized (rssiWindow) {
            for (int value : rssiWindow) {
                sum += value;
                count++;
            }
        }
        final int avg = count == 0 ? rssi : Math.round((float) sum / count);

        runOnUiThread(() -> updateTag(tagName, rssi, avg));
    }

    private void updateTag(String name, int rssi, int avg) {
        tagNameText.setText(name);
        rssiText.setText("RSSI  " + rssi + " dBm");
        avgText.setText("ค่าเฉลี่ย " + rssiWindow.size() + " ครั้ง: " + avg + " dBm");
        signalText.setText("ระดับสัญญาณ: " + signalLabel(avg));

        String time = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
        lastSeenText.setText("พบล่าสุด: " + time);
        scanStateText.setText("พบ " + name);
    }

    private String signalLabel(int rssi) {
        if (rssi >= -55) return "แรงมาก / ใกล้มาก";
        if (rssi >= -65) return "แรง / ใกล้";
        if (rssi >= -75) return "ปานกลาง";
        if (rssi >= -85) return "อ่อน";
        return "อ่อนมาก / ไกล";
    }

    private void updateButtons() {
        if (startButton == null || stopButton == null) return;
        startButton.setEnabled(!scanning);
        stopButton.setEnabled(scanning);
    }

    @Override
    protected void onDestroy() {
        stopScan();
        super.onDestroy();
    }

    private TextView text(String value, int sp, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(value);
        tv.setTextSize(sp);
        tv.setTextColor(Color.rgb(25, 25, 25));
        if (bold) tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        return tv;
    }

    private LinearLayout.LayoutParams fullWidth() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    private LinearLayout.LayoutParams weightedWithMargin() {
        LinearLayout.LayoutParams p = weighted();
        p.setMargins(dp(10), 0, 0, 0);
        return p;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
