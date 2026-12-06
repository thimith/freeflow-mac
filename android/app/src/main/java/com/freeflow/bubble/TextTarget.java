package com.freeflow.bubble;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.accessibility.AccessibilityNodeInfo;

/** Reads and writes the text field you're typing in, through Accessibility. */
public final class TextTarget {
    public final AccessibilityNodeInfo node;

    public TextTarget(AccessibilityNodeInfo node) { this.node = node; }

    public boolean alive() {
        try { return node.refresh() && node.isEditable(); } catch (Exception e) { return false; }
    }

    /** Current text, without the grey hint/placeholder some apps report as text. */
    public String text() {
        node.refresh();
        if (node.isShowingHintText()) return "";
        CharSequence cs = node.getText();
        if (cs == null) return "";
        String t = cs.toString();
        // Many apps (WhatsApp, Instagram…) report their grey placeholder as the text of an empty box.
        CharSequence hint = node.getHintText();
        if (hint != null && clean(t).equalsIgnoreCase(clean(hint.toString()))) return "";
        // WhatsApp reports its grey "Message" as the text of an empty box and puts the cursor after it,
        // so the cursor position can't be trusted: a box holding exactly a known placeholder is empty.
        if (isPlaceholder(t)) return "";
        return t;
    }

    private static final String[] PLACEHOLDERS = {
            "message", "messages", "mensaje", "mensagem", "type a message", "write a message", "send a message",
            "escribe un mensaje", "escribir un mensaje", "écrire un message", "votre message", "message…", "mensaje…",
            "add a comment", "add a comment…", "agrega un comentario…", "search", "buscar", "rechercher",
            "type here", "enter text", "reply", "responder", "répondre", "text message", "rcs message", "sms",
            "mensaje de texto", "chat", "aa", "messaggio", "nachricht", "bericht", "écrire un message",
            "escribe un mensaje aquí", "type a message here", "write a comment", "escribe un comentario"};

    /** Trims spaces and invisible characters (zero-width spaces, direction marks) apps sometimes add to hints. */
    private static String clean(String t) {
        return t.replaceAll("[\\u200B-\\u200F\\u202A-\\u202E\\u2060\\uFEFF]", "").trim();
    }

    private static boolean isPlaceholder(String t) {
        String l = clean(t).toLowerCase().replaceAll("[.…]+$", "").trim();
        if (l.isEmpty()) return true;
        for (String p : PLACEHOLDERS) if (l.equals(p)) return true;
        return false;
    }

    public int[] selection(String cur) {
        int s = node.getTextSelectionStart(), e = node.getTextSelectionEnd();
        if (s < 0 || s > cur.length() || e < 0 || e > cur.length()) { s = cur.length(); e = s; }
        if (e < s) { int x = s; s = e; e = x; }
        return new int[]{s, e};
    }

    /** Selected text if there's a selection, otherwise everything. */
    public String selectedOrAll() {
        String cur = text();
        int[] sel = selection(cur);
        return sel[0] != sel[1] ? cur.substring(sel[0], sel[1]) : cur;
    }

    /** Inserts at the cursor (replacing any selection), with a space before when needed. */
    public boolean insert(Context ctx, String ins) {
        String cur = text();
        int[] sel = selection(cur);
        if (sel[0] > 0 && !Character.isWhitespace(cur.charAt(sel[0] - 1)) && !ins.isEmpty()
                && !Character.isWhitespace(ins.charAt(0)) && ".,!?;:)".indexOf(ins.charAt(0)) < 0) ins = " " + ins;
        String next = cur.substring(0, sel[0]) + ins + cur.substring(sel[1]);
        // web pages (Instagram, WhatsApp Web… in Chrome) ignore "set text" on their message boxes,
        // but they do accept a paste — exactly like a keyboard's clipboard button
        if (isWeb()) { Diag.log("insert: web page → paste"); return paste(ctx, ins); }
        if (setText(next, sel[0] + ins.length())) {
            // some apps (WhatsApp…) take a moment to show what we set: give them up to ~0.6 s before
            // deciding it failed — pasting too early is what made the text appear twice
            for (int i = 0; i < 7; i++) {
                if (stuck(ins)) return true;
                android.os.SystemClock.sleep(90);
            }
            if (stuck(ins)) return true;
        }
        Diag.log("insert: set text didn't stick → paste (backup)");
        return paste(ctx, ins);
    }

    /** Is this text box inside a web page (Chrome / WebView)? */
    public boolean isWeb() {
        AccessibilityNodeInfo n = node;
        for (int i = 0; i < 40 && n != null; i++) {
            CharSequence cn = n.getClassName();
            if (cn != null && cn.toString().contains("WebView")) return true;
            n = n.getParent();
        }
        return false;
    }

    /** Is this text already in the box? (so a backup paste never doubles it) */
    public boolean has(String ins) { return ins != null && !ins.trim().isEmpty() && stuck(ins); }

    /** Did the app actually keep what we set? (some silently ignore it) */
    private boolean stuck(String ins) {
        try {
            node.refresh();
            CharSequence t = node.getText();
            String want = ins.trim();
            return t != null && (want.isEmpty() || t.toString().contains(want.length() > 24 ? want.substring(0, 24) : want));
        } catch (Exception e) { return true; }
    }

    /** Replaces the selection (or all text) with {@code with}. */
    public boolean replaceSelectedOrAll(Context ctx, String with) {
        String cur = text();
        int[] sel = selection(cur);
        String next;
        int cursor;
        if (isWeb()) {   // select what to replace, then paste over it
            Bundle b = new Bundle();
            b.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, sel[0] != sel[1] ? sel[0] : 0);
            b.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, sel[0] != sel[1] ? sel[1] : cur.length());
            node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, b);
            return paste(ctx, with);
        }
        if (sel[0] != sel[1]) { next = cur.substring(0, sel[0]) + with + cur.substring(sel[1]); cursor = sel[0] + with.length(); }
        else { next = with; cursor = with.length(); }
        return setText(next, cursor);
    }

    /** Select what to replace (the selection, or everything) and paste over it. */
    public boolean pasteOverSelectionOrAll(Context ctx, String with) {
        try { node.refresh(); } catch (Exception ignored) { }
        String cur = text();
        int[] sel = selection(cur);
        Bundle b = new Bundle();
        b.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, sel[0] != sel[1] ? sel[0] : 0);
        b.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, sel[0] != sel[1] ? sel[1] : cur.length());
        node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, b);
        return paste(ctx, with);
    }

    public boolean setText(String all, int cursor) {
        Bundle a = new Bundle();
        a.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, all);
        boolean ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, a);
        if (ok) {
            Bundle b = new Bundle();
            int c = Math.max(0, Math.min(cursor, all.length()));
            b.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, c);
            b.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, c);
            node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, b);
        }
        return ok;
    }

    /** Fallback for fields that refuse SET_TEXT (some web views): put it on the clipboard and paste. */
    private boolean paste(Context ctx, String ins) {
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData before = null;
        try { before = cm.getPrimaryClip(); } catch (Exception ignored) { }
        cm.setPrimaryClip(ClipData.newPlainText("VoxFlow", ins));
        boolean ok = node.performAction(AccessibilityNodeInfo.ACTION_PASTE);
        // put back whatever you had copied, once the paste has gone through
        final ClipData restore = before;
        if (restore != null) new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            try { cm.setPrimaryClip(restore); } catch (Exception ignored) { }
        }, 1500);
        return ok;
    }
}
