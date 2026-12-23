package org.openaok.game;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

final class ControlSettings {
    static final String[] SHORTCUTS = {"Cancel / deselect", "Idle villager", "Idle military",
            "Town Center", "Find selection", "Menu", "Objectives", "Tech tree",
            "Group 1", "Group 2", "Group 3", "Group 4"};
    static final int DEFAULT_KEYS = 0xff;
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("controls", Context.MODE_PRIVATE); }
    static void attach(Context c, Intent i) {
        SharedPreferences p = prefs(c);
        i.putExtra("classic", p.getBoolean("classic", false));
        i.putExtra("hold", p.getInt("hold", 300));
        i.putExtra("slop", p.getInt("slop", 100));
        i.putExtra("twoTap", p.getBoolean("twoTap", true));
        i.putExtra("rail", p.getBoolean("rail", true));
        i.putExtra("keys", p.getInt("keys", DEFAULT_KEYS));
        i.putExtra("opacity", p.getInt("opacity", 85));
        i.putExtra("size", p.getInt("size", 90));
        i.putExtra("pan", p.getInt("pan", 100));
        i.putExtra("zoom", p.getInt("zoom", 100));
        i.putExtra("velocity", p.getInt("velocity", 100));
        i.putExtra("boxDelay", p.getInt("boxDelay", 170));
        i.putExtra("verbose", p.getBoolean("verbose", false));
        i.putExtra(GameActivity.EXTRA_SINGLE, p.getBoolean("single", false));
    }
    private ControlSettings() {}
}
