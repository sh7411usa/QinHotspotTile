package com.sh7411usa.qinhotspottile;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

public class QinHotspotTileService extends TileService {

    private BroadcastReceiver hotspotReceiver;

    @Override
    public void onStartListening() {
        super.onStartListening();
        registerHotspotReceiver();
        updateTile();
    }

    @Override
    public void onStopListening() {
        super.onStopListening();
        if (hotspotReceiver != null) {
            unregisterReceiver(hotspotReceiver);
            hotspotReceiver = null;
        }
    }

    @Override
    public void onClick() {
        super.onClick();
        boolean isEnabled = isHotspotEnabled();
        if (hasRootAccess()) {
            toggleHotspotRoot(!isEnabled);
        } else {
            openTetherSettings();
        }

        // small delay helps state settle
        new Handler(Looper.getMainLooper()).postDelayed(this::updateTile, 500);
    }


    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) return;

        if (isHotspotEnabled()) {
            tile.setState(Tile.STATE_ACTIVE);
        } else {
            tile.setState(Tile.STATE_INACTIVE);
        }

        tile.updateTile();
    }

    private void toggleHotspotRoot(boolean enable) {

        try{
            String command = String.format("service call wifi %s", enable ? "47" : "49");
            runSuCommand(command);
        } catch (Exception e){
            e.printStackTrace();
        }
    }

    public static String runSuCommand(String command) {

        //technically overkill to capture and return output - could really just ignore output, but
        //it does the trick, and output may be necessary in the future.

        StringBuilder output = new StringBuilder();

        Process process = null;
        BufferedReader stdout = null;
        BufferedReader stderr = null;

        try {

            process = Runtime.getRuntime().exec(new String[]{"su", "-c", command});

            stdout = new BufferedReader(
                    new InputStreamReader(process.getInputStream()));

            stderr = new BufferedReader(
                    new InputStreamReader(process.getErrorStream()));

            String line;

            while ((line = stdout.readLine()) != null) {
                output.append(line).append('\n');
            }

            StringBuilder errorOutput = new StringBuilder();

            while ((line = stderr.readLine()) != null) {
                errorOutput.append(line).append('\n');
            }

            int exitCode = process.waitFor();

            if (exitCode != 0) {
                Log.e("QinHotspotTileService", "runSuCommandForOutput: exitCode=" + exitCode);
                Log.e("QinHotspotTileService", "stderr=\n" + errorOutput);
            }

        } catch (Exception e) {
            Log.e("QinHotspotTileService", "runSuCommandForOutput failed", e);
        } finally {

            try {
                if (stdout != null) stdout.close();
            } catch (Exception ignored) {}

            try {
                if (stderr != null) stderr.close();
            } catch (Exception ignored) {}

            if (process != null) {
                process.destroy();
            }
        }

        return output.toString();

    }

    /***
     * Check if app has root access.
     * @return
     */
    public static boolean hasRootAccess() {
        try {
            Process process = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(process.getOutputStream());

            os.writeBytes("exit\n");
            os.flush();

            int result = process.waitFor();
            return result == 0;

        } catch (Exception e) {
            return false;
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private void openTetherSettings() {
        if (QinHotspotTileService.hasRootAccess()) {
            QinHotspotTileService.runSuCommand("am start -n com.android.settings/com.android.settings.SubSettings -e :settings:show_fragment com.android.settings.wifi.tether.WifiTetherSettings");
        } else {
            new Intent();
            Intent intent = new Intent("android.settings.TETHER_SETTINGS");
            intent.addFlags(Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivityAndCollapse(intent);
        }
    }

    /***
     * Check is hotspot is currently active.
     * @return
     */
    private boolean isHotspotEnabled() {
        try {
            WifiManager wifiManager =
                    (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);

            Method method = wifiManager.getClass()
                    .getDeclaredMethod("isWifiApEnabled");

            method.setAccessible(true);
            try {
                return (boolean) method.invoke(wifiManager);
            } catch (Exception e) {
                e.printStackTrace();
                return false;
            }

        } catch (Exception e) {
            return false;
        }
    }

    /***
     * Register a receiver that gets a callback when hotspot is enabled or disabled.
     * Used to update the tile (active, not active).
     */
    private void registerHotspotReceiver() {
        if (hotspotReceiver != null) return;

        hotspotReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                updateTile();
            }
        };

        IntentFilter filter = new IntentFilter();
        filter.addAction("android.net.wifi.WIFI_AP_STATE_CHANGED");
        registerReceiver(hotspotReceiver, filter);
    }

}
