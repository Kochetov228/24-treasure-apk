package com.kochetov228.treasure;

import android.content.Context;
import android.content.SharedPreferences;

public final class AppPrefs {
    private static final String FILE = "treasure";
    private final SharedPreferences sp;

    public AppPrefs(Context context) {
        sp = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public float baseline() {
        return sp.getFloat("baseline", 0f);
    }

    public void setBaseline(float value) {
        sp.edit().putFloat("baseline", value).apply();
    }

    public boolean sound() {
        return sp.getBoolean("sound", true);
    }

    public void setSound(boolean value) {
        sp.edit().putBoolean("sound", value).apply();
    }

    public boolean vibration() {
        return sp.getBoolean("vibration", true);
    }

    public void setVibration(boolean value) {
        sp.edit().putBoolean("vibration", value).apply();
    }
}
