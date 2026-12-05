package com.freeflow.bubble;

import android.content.Context;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Proofreads saved words with the AI and fixes any mistakes, so you never learn something wrong. */
final class Cleanup {
    private Cleanup() { }

    interface Done { void fixed(int n); }   // n < 0 = couldn't check

    private static volatile boolean running;

    static void run(Context ctx, Done done) {
        if (running) return;
        running = true;
        final Context c = ctx.getApplicationContext();
        new Thread(() -> {
            int fixed = 0;
            boolean ok = true;
            try {
                Prefs prefs = new Prefs(c);
                List<AskHistory.Item> items = AskHistory.all(c);
                List<String[]> batch = new ArrayList<>();
                Map<String, Long> ids = new HashMap<>();
                int n = 0;
                for (AskHistory.Item it : items) {
                    if (!it.translation) continue;
                    String id = String.valueOf(n++);
                    ids.put(id, it.at);
                    batch.add(new String[]{id, ReviewActivity.sourceOf(it.question), it.answer});
                    if (batch.size() == 30) { fixed += apply(c, prefs, batch, ids); batch.clear(); }
                }
                if (!batch.isEmpty()) fixed += apply(c, prefs, batch, ids);
                c.getSharedPreferences("ask_history", Context.MODE_PRIVATE).edit().putBoolean("cleaned_v1", true).apply();
                Diag.log("clean-up: fixed " + fixed + " saved words");
            } catch (Exception e) {
                ok = false;
                Diag.error("clean-up", e);
            } finally {
                running = false;
            }
            if (done != null) done.fixed(ok ? fixed : -1);
        }).start();
    }

    private static int apply(Context c, Prefs prefs, List<String[]> batch, Map<String, Long> ids) throws Exception {
        int fixed = 0;
        for (String[] f : Groq.fixPairs(prefs, batch)) {
            Long at = ids.get(f[0]);
            if (at == null || f[1].isEmpty() || f[2].isEmpty()) continue;
            AskHistory.update(c, at, f[1], f[2]);
            fixed++;
        }
        return fixed;
    }
}
