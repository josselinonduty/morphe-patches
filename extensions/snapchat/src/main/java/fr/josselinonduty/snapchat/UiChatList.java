package fr.josselinonduty.snapchat;

import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class UiChatList {
    private UiChatList() {}

    public static final int MY_AI = 1;
    public static final int TEAM_SNAPCHAT = 2;
    public static final int GAMES = 4;

    // Rows enabled by the patches present in the build.
    private static volatile int enabled;
    private static boolean warned;

    // The row model's toString() prints one "feedDisplayName: <name>" line, and the friend variant.
    private static final Pattern MY_AI_ROW =
        Pattern.compile("(?m)(?:feedDisplayName|friendDisplayName): My AI$");
    private static final Pattern TEAM_ROW =
        Pattern.compile("(?m)(?:feedDisplayName|friendDisplayName): Team Snapchat$");

    // The shortcut model's toString() starts with "Shortcut(id=<id>,".
    private static final Pattern SHORTCUT_ID = Pattern.compile("^Shortcut\\(id=([^,]*),");

    public static void enable(int mask) {
        enabled |= mask;
    }

    /** Called on every row bind. Rows are recycled, so a shown row is restored too. */
    public static void bind(Object binder, Object model) {
        if (binder == null || model == null) return;
        View row = container(binder);
        if (row != null) setHidden(row, isHidden(model.toString()));
    }

    /** Drops the shortcuts of the bar above the Chat list that a switch hides. */
    public static List<?> filterShortcuts(List<?> shortcuts) {
        if (shortcuts == null || enabled == 0) return shortcuts;
        List<Object> kept = new ArrayList<>(shortcuts.size());
        for (Object shortcut : shortcuts) {
            if (!hiddenShortcut(String.valueOf(shortcut))) kept.add(shortcut);
        }
        return kept.size() == shortcuts.size() ? shortcuts : kept;
    }

    private static boolean hiddenShortcut(String shortcut) {
        Matcher id = SHORTCUT_ID.matcher(shortcut);
        if (!id.find()) return false;
        switch (id.group(1)) {
            case "my_ai-list-id":
                return (enabled & MY_AI) != 0 && Features.isOn(Features.MY_AI);
            case "games-chat-list-id":
                return (enabled & GAMES) != 0 && Features.isOn(Features.HIDE_GAMES);
            default:
                return false;
        }
    }

    private static boolean isHidden(String model) {
        if (!warned && !model.contains("feedDisplayName: ")) {
            warned = true;
            Log.w("PatchSettings", "chat row model has no display name, rows are not hidden");
        }
        return matches(MY_AI, Features.MY_AI, MY_AI_ROW, model)
            || matches(TEAM_SNAPCHAT, Features.TEAM_SNAPCHAT, TEAM_ROW, model);
    }

    private static boolean matches(int row, String feature, Pattern name, String model) {
        return (enabled & row) != 0 && Features.isOn(feature) && name.matcher(model).find();
    }

    /** The row's view is the binder's only FrameLayout field. */
    private static View container(Object binder) {
        for (Field field : binder.getClass().getDeclaredFields()) {
            if (field.getType() != FrameLayout.class) continue;
            try {
                field.setAccessible(true);
                return (View) field.get(binder);
            } catch (ReflectiveOperationException e) {
                return null;
            }
        }
        return null;
    }

    private static void setHidden(View row, boolean hidden) {
        ViewGroup.LayoutParams lp = row.getLayoutParams();
        if (lp != null) {
            int height = hidden ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT;
            if (lp.height != height) {
                lp.height = height;
                row.setLayoutParams(lp);
            }
        }
        row.setVisibility(hidden ? View.GONE : View.VISIBLE);
    }
}
