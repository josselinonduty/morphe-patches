package fr.josselinonduty.snapchat;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

/**
 * Runtime switches for the applied patches. A switch defaults to on, so a patched app behaves
 * the same until the user turns something off in the patch settings screen.
 */
public final class Features {
    private Features() {}

    static final String PREFS = "fr.josselinonduty.snapchat";

    static final String ADS = "ads";
    static final String GAMES_TAB = "games_tab";
    static final String MAP_TAB = "map_tab";
    static final String STORIES_TAB = "stories_tab";
    static final String SPOTLIGHT_TAB = "spotlight_tab";
    static final String MY_AI = "my_ai";
    static final String TEAM_SNAPCHAT = "team_snapchat";
    static final String LOCATION = "location";

    private static volatile Application app;

    static void attach(Application application) {
        app = application;
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean isOn(String key) {
        try {
            return app == null || prefs(app).getBoolean(key, true);
        } catch (RuntimeException error) {
            return true; // Called before the Application has a base context.
        }
    }

    // Hooks called from patched bytecode.

    public static boolean blockAds() {
        return isOn(ADS);
    }

    public static boolean blockLocation() {
        return isOn(LOCATION);
    }

    public static boolean keepGamesButton(boolean present) {
        return present && !isOn(GAMES_TAB);
    }

    public static Object gamesPlugin(Object plugin) {
        return isOn(GAMES_TAB) ? null : plugin;
    }
}
