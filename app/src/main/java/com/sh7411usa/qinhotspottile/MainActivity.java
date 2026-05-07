package com.sh7411usa.qinhotspottile;

import android.content.Intent;

import android.app.Activity;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.Nullable;

import java.util.Objects;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);
        SharedPreferences prefs =
                getSharedPreferences("prefs", MODE_PRIVATE);

        boolean firstRun = prefs.getBoolean("first_run", true);

        if (firstRun) {

            prefs.edit().putBoolean("first_run", false).apply();

            disableLauncherIcon();

            //request SU access
            String out = QinHotspotTileService.runSuCommand("echo hello");
            if (out.trim().contains("hello")){
                Toast.makeText(this,
                        "[ROOT] Hotspot Tile set up complete.",
                        Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this,
                        "Hotspot Tile set up complete without ROOT.",
                        Toast.LENGTH_LONG).show();
            }

        }

        if (Objects.equals(getIntent().getAction(), "android.service.quicksettings.action.QS_TILE_PREFERENCES")){
            launchTetherSettings();
        }

        finish();
    }

    private void disableLauncherIcon() {
        PackageManager pm = getPackageManager();

        pm.setComponentEnabledSetting(
                new ComponentName(this, getPackageName() + ".LauncherAlias"),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
        );
    }

    public void launchTetherSettings(){
        if (QinHotspotTileService.hasRootAccess()) {
            QinHotspotTileService.runSuCommand("am start -n com.android.settings/com.android.settings.SubSettings -e :settings:show_fragment com.android.settings.wifi.tether.WifiTetherSettings");
        } else {
            new Intent();
            Intent intent = new Intent("android.settings.TETHER_SETTINGS");
            intent.addFlags(Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        }
    }
}
