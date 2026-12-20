package fr.josselinonduty.snapchat;

import android.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class UiTabs {
    private UiTabs() {}

    public static final int MAP = 1;
    public static final int STORIES = 2;
    public static final int SPOTLIGHT = 4;

    private static final Pattern PAGE_TYPE = Pattern.compile("\\bpageType=(\\w+)");

    private static int hidden;
    // The app's tab model getter returns a cached list; the bar controller relies on that
    // stability (a fresh list per call breaks the selected-tab icon). Cache per source list.
    private static List<?> source;
    private static int sourceMask;
    private static List<Object> cached;

    public static synchronized void hide(int mask) {
        hidden |= mask;
    }

    public static synchronized List<Object> filter(List<?> tabs) {
        int mask = hidden & userMask();
        if (cached != null && tabs == source && mask == sourceMask) {
            return cached;
        }
        List<Object> kept = new ArrayList<>();
        for (Object tab : tabs) {
            if ((mask & maskOf(tab)) == 0) {
                kept.add(tab);
            }
        }
        source = tabs;
        sourceMask = mask;
        cached = Collections.unmodifiableList(kept);
        return cached;
    }

    private static int userMask() {
        return (Features.isOn(Features.MAP_TAB) ? MAP : 0)
                | (Features.isOn(Features.STORIES_TAB) ? STORIES : 0)
                | (Features.isOn(Features.SPOTLIGHT_TAB) ? SPOTLIGHT : 0);
    }

    private static int maskOf(Object tab) {
        // The labels of the tab's toString() survive obfuscation, unlike its field names.
        Matcher page = PAGE_TYPE.matcher(tab.toString());
        if (!page.find()) {
            Log.w("PatchSettings", "tab without a page type, kept: " + tab);
            return 0;
        }
        switch (page.group(1)) {
            case "Map": return MAP;
            case "DiscoverFeed": return STORIES;
            case "Spotlight":
            // Takes Spotlight's place on some accounts.
            case "SEARCH_V2_FIFTH_TAB_MAIN_PAGE_TYPE": return SPOTLIGHT;
            default: return 0;
        }
    }
}
