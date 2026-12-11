// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

/**
 * An IPA file shared to iDroid (ACTION_SEND, SEND_MULTIPLE) or opened with it (ACTION_VIEW),
 * from a file manager or any app: handed to MainActivity, which comes to the front (starting
 * iOS if it is not running) and has it installed (Installer). Nothing of its own shows.
 */
public final class InstallActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Setup.needed(this)) {
            Toast.makeText(this, R.string.ipa_no_ios, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        // Apps are the iPhone's: its installer daemon takes them, and a watch has none.
        if (Device.current(this) != Device.PHONE) {
            Toast.makeText(this, R.string.ipa_phone_only, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        ClipData clip = null;
        for (Uri u : files(getIntent())) {
            String name = Installer.displayName(this, u);
            // A provider that does not say the name: the contents decide (Installer).
            if (name != null && !name.toLowerCase(Locale.ROOT).endsWith(".ipa")) {
                Toast.makeText(this, getString(R.string.ipa_not_ipa, name), Toast.LENGTH_LONG).show();
                continue;
            }
            if (clip == null) clip = ClipData.newRawUri(null, u);
            else clip.addItem(new ClipData.Item(u));
        }
        if (clip == null) {
            finish();
            return;
        }
        // Any app can start this exported activity with a file it grants read on. The user sees
        // what would be installed, so no app installs one silently.
        final ClipData install = clip;
        String name = Installer.displayName(this, clip.getItemAt(0).getUri());
        new AlertDialog.Builder(this)
                .setTitle(R.string.ipa_confirm_title)
                .setMessage(getString(R.string.ipa_confirm_body,
                        name != null ? name : String.valueOf(clip.getItemAt(0).getUri())))
                .setPositiveButton(R.string.ipa_confirm_install, (d, w) -> hand(install))
                .setNegativeButton(android.R.string.cancel, (d, w) -> finish())
                .setOnCancelListener(d -> finish())
                .show();
    }

    /** MainActivity's, once the user agreed: the clip, its read permission and the token. */
    private void hand(ClipData clip) {
        // The permission to read the files goes with the clip to MainActivity, which keeps it
        // while it lives (this activity is gone by the time they are read). The token tells
        // MainActivity this is the install the user agreed to, not an intent another app made.
        Intent i = new Intent(this, MainActivity.class)
                .setAction(Installer.ACTION)
                .putExtra(Installer.EXTRA_TOKEN, Installer.begin())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(clip);
        try {
            startActivity(i);
        } catch (SecurityException e) {  // the sender did not let iDroid read them
            Toast.makeText(this, getString(R.string.ipa_read_failed, clip.getItemAt(0).getUri()), Toast.LENGTH_LONG).show();
        }
        finish();
    }

    private static ArrayList<Uri> files(Intent intent) {
        ArrayList<Uri> out = new ArrayList<>();
        String action = intent == null ? null : intent.getAction();
        if (Intent.ACTION_VIEW.equals(action) && intent.getData() != null) {
            out.add(intent.getData());
        } else if (Intent.ACTION_SEND.equals(action)) {
            Uri u = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (u != null) out.add(u);
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(action)) {
            ArrayList<Uri> us = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (us != null) out.addAll(us);
        }
        return out;
    }
}
