package com.freeflow.bubble;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * "Add to FreeFlow words" in the text-selection menu of any app.
 * Select what dictation got wrong ("in Vigado"), type what it should be ("Envigado") → saved as a fix,
 * and the selection is corrected in place when the box allows it. Leave it empty to just learn the spelling.
 */
public class AddWordActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        CharSequence cs = getIntent().getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
        final String heard = cs == null ? "" : cs.toString().trim();
        final boolean readOnly = getIntent().getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true);
        if (heard.isEmpty() || heard.length() > 60) {
            Toast.makeText(this, heard.isEmpty() ? "Select a word first" : "Select just the word or name", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        int pad = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 20, getResources().getDisplayMetrics());
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);
        TextView info = new TextView(this);
        info.setText("Heard: “" + heard + "”\n\nShould be (leave empty if it's already spelled right):");
        box.addView(info);
        EditText right = new EditText(this);
        right.setSingleLine(true);
        right.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        right.setHint(heard);
        box.addView(right);

        AlertDialog dlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Add to FreeFlow words")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    String fix = right.getText().toString().trim();
                    save(heard, fix);
                    if (!fix.isEmpty() && !readOnly) {
                        // replace the selected text with the corrected spelling
                        setResult(RESULT_OK, new Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, fix));
                    }
                    Toast.makeText(this, fix.isEmpty() ? "“" + heard + "” added to your words" : "Fixed: " + heard + " → " + fix,
                            Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton("Cancel", (d, w) -> finish())
                .setOnCancelListener(d -> finish())
                .create();
        if (dlg.getWindow() != null)
            dlg.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dlg.show();
        right.requestFocus();
    }

    private void save(String heard, String fix) {
        Prefs prefs = new Prefs(this);
        String line = fix.isEmpty() || fix.equalsIgnoreCase(heard) ? (fix.isEmpty() ? heard : fix) : heard + " -> " + fix;
        String cur = prefs.dictionary();
        for (String l : cur.split("\n")) if (l.trim().equalsIgnoreCase(line)) return;   // already there
        prefs.dictionary(cur.trim().isEmpty() ? line : cur.replaceAll("\\s+$", "") + "\n" + line);
    }
}
