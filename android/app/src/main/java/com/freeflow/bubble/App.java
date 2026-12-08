package com.freeflow.bubble;

import android.app.Application;

/** Runs first in every start of YaVoz: keeps the log going and the "bubble is off" check scheduled. */
public final class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Diag.init(this);
        try { BubbleWatch.schedule(this); } catch (Throwable t) { Diag.error("watch schedule", t); }
    }
}
