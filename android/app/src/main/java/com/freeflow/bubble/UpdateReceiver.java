package com.freeflow.bubble;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Android's answer about the update: show its "Update this app?" screen, or say what went wrong. */
public class UpdateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @SuppressWarnings("deprecation")
            Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { c.startActivity(confirm); } catch (Exception e) { Diag.error("update confirm", e); }
            }
        } else if (status != PackageInstaller.STATUS_SUCCESS) {
            String msg = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Diag.log("update failed: " + status + " " + msg);
            String hint = L.t("Update blocked. On Samsung, turn off Auto Blocker for a moment (Settings → Security and privacy → Auto Blocker) and try again.");
            Toast.makeText(c, status == PackageInstaller.STATUS_FAILURE_ABORTED ? L.t("Update cancelled") : hint, Toast.LENGTH_LONG).show();
        }
    }
}
