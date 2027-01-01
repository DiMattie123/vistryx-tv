// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.SparseArray;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.List;

/**
 * Operating other apps on Android 8 to 12, through the buttons and fields that an app itself marks for accessibility
 * services. Newer devices only use forceStop from this, to close an app, and fullScreen, if you press that button on
 * your phone.
 */
class Nodes {
    private static final int DEEP = 60;
    private final AccessibilityService service;
    private int display = -1, width, height;
    /** We don't get the text of a password field back, so we remember what we just typed in it ourselves. */
    private AccessibilityNodeInfo secretField;
    private String secret = "";

    Nodes(AccessibilityService s) { service = s; }

    void screen(int display, int width, int height) {
        this.display = display;
        this.width = width;
        this.height = height;
    }

    /** The app in front on the DeX display. */
    AccessibilityNodeInfo root() {
        if (Can.sdk >= 30 && display >= 0) {
            SparseArray<List<AccessibilityWindowInfo>> all = service.getWindowsOnAllDisplays();
            List<AccessibilityWindowInfo> here = all == null ? null : all.get(display);
            if (here != null) {
                AccessibilityWindowInfo best = null;
                for (AccessibilityWindowInfo w : here) {
                    if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                    if (w.isFocused()) { best = w; break; }
                    if (best == null) best = w; // the top one comes first
                }
                return best == null ? null : best.getRoot();
            }
        }
        AccessibilityNodeInfo r = service.getRootInActiveWindow();
        if (r == null || display <= 0) return r;
        // Android 9 and 10 don't say on which display this is. Bigger than the TV means: it is on the device itself.
        Rect b = bounds(r);
        return b.right > width || b.bottom > height ? null : r;
    }

    private static Rect bounds(AccessibilityNodeInfo n) {
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        return r;
    }

    AccessibilityNodeInfo focus(AccessibilityNodeInfo root) {
        return root == null ? null : root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
    }

    /** To the next button in this direction (View.FOCUS_...), or scroll if there is none left. */
    boolean arrow(int way) {
        AccessibilityNodeInfo root = root(), f = focus(root);
        if (root == null) return false;
        if (f == null) {
            AccessibilityNodeInfo first = first(root, 0);
            return first != null && first.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        }
        AccessibilityNodeInfo n = next(f, way);
        if (n != null && !n.equals(f) && n.performAction(AccessibilityNodeInfo.ACTION_FOCUS)) return true;
        boolean on = way == android.view.View.FOCUS_DOWN || way == android.view.View.FOCUS_RIGHT;
        return act(f, on ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
    }

    AccessibilityNodeInfo next(AccessibilityNodeInfo from, int way) { return from.focusSearch(way); }

    private static AccessibilityNodeInfo first(AccessibilityNodeInfo n, int deep) {
        if (n == null || deep > DEEP || !n.isVisibleToUser()) return null;
        if (n.isFocusable() && n.isEnabled() && !n.isScrollable()) return n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo f = first(n.getChild(i), deep + 1);
            if (f != null) return f;
        }
        return null;
    }

    /** On what is selected now. */
    boolean press(boolean hold) {
        AccessibilityNodeInfo f = focus(root());
        return f != null && act(f, hold ? AccessibilityNodeInfo.ACTION_LONG_CLICK : AccessibilityNodeInfo.ACTION_CLICK);
    }

    /** What YouTube last reported as selected. */
    AccessibilityNodeInfo lastFocus;
    /** What we tap, after choose. */
    final Rect pick = new Rect();
    /** For the report, without anything from the app itself. */
    String about = "";
    private AccessibilityNodeInfo picked;
    private final Rect pickedAt = new Rect(), playerBefore = new Rect();
    private int windowBefore, pickedWords;

    /** Is the same part still there, with the same text? We only remember a number, not the text. */
    private boolean there(AccessibilityNodeInfo n, int deep) {
        if (n == null || deep > DEEP || !n.isVisibleToUser()) return false;
        if (!far(bounds(n), pickedAt) && words(n, 0) == pickedWords) return true;
        for (int i = 0; i < n.getChildCount(); i++) if (there(n.getChild(i), deep + 1)) return true;
        return false;
    }

    private static int words(AccessibilityNodeInfo n, int deep) {
        if (n == null || deep > 8) return 0;
        int h = 31 * plain(n.getText()).hashCode() + plain(n.getContentDescription()).hashCode();
        for (int i = 0; i < n.getChildCount(); i++) h = 31 * h + words(n.getChild(i), deep + 1);
        return h;
    }

    /** Looks for what is selected now. Returns null if we can tap it, and otherwise why not, for the report. */
    String choose() {
        if (Can.sdk >= 33 && service != null) service.clearCache();
        about = "";
        AccessibilityNodeInfo r = root(), f = focus(r);
        if (r == null) return "no window";
        String how = "focus";
        if (f == null) { f = marked(r, 0); how = "marked"; }
        if (f == null && lastFocus != null && lastFocus.refresh() && lastFocus.isVisibleToUser()) { f = lastFocus; how = "last event"; }
        if (f == null) return "nothing chosen";
        if (f.isEditable()) return "a text field";
        Rect whole = bounds(r), at = bounds(f);
        if (!at.intersect(whole) || !at.intersect(0, 0, width, height) || at.width() < 8 || at.height() < 8) return "chosen item is off the screen";
        String size = at.width() + "x" + at.height();
        String id = f.getViewIdResourceName();
        if (id != null && id.contains("player") && at.width() >= width * .5f) return "the player, " + size;
        // No video in a list is this big, this is the whole page: a tap there would hit something else.
        if (at.width() >= width * .9f && at.height() >= height * .8f) return "chosen item is the whole page, " + size;
        // Sometimes a box around the video is selected: then we tap the largest part in it where that is possible.
        picked = f.isClickable() ? f : largest(f, 0);
        boolean inner = picked != null && picked != f;
        if (picked == null) picked = f;
        pick.set(bounds(picked));
        if (!pick.intersect(at)) pick.set(at);
        pickedAt.set(bounds(picked));
        pickedWords = words(picked, 0);
        windowBefore = r.getWindowId();
        playerNow(r, playerBefore);
        about = how + ", " + kind(f) + " " + size + (f.isClickable() ? " clickable" : "") + ", " + f.getChildCount() + " parts" + (inner ? ", inner " + kind(picked) + " " + pick.width() + "x" + pick.height() : "") + " at " + pick.centerX() + "," + pick.centerY();
        return null;
    }

    private static String kind(AccessibilityNodeInfo n) {
        String c = String.valueOf(n.getClassName());
        return c.startsWith("android.") || c.startsWith("androidx.") ? c.substring(c.lastIndexOf('.') + 1) : "own view";
    }

    private static AccessibilityNodeInfo marked(AccessibilityNodeInfo n, int deep) {
        if (n == null || deep > DEEP || !n.isVisibleToUser()) return null;
        for (int i = 0; i < n.getChildCount(); i++) { AccessibilityNodeInfo f = marked(n.getChild(i), deep + 1); if (f != null) return f; }
        return n.isFocused() ? n : null;
    }

    private static AccessibilityNodeInfo largest(AccessibilityNodeInfo in, int deep) {
        AccessibilityNodeInfo best = null;
        for (int i = 0; deep < DEEP && i < in.getChildCount(); i++) {
            AccessibilityNodeInfo c = in.getChild(i);
            if (c == null || !c.isVisibleToUser()) continue;
            if (!c.isClickable()) c = largest(c, deep + 1);
            if (c != null && (best == null || area(c) > area(best))) best = c;
        }
        return best;
    }

    private static long area(AccessibilityNodeInfo n) { Rect r = bounds(n); return r.width() * (long) r.height(); }

    private void playerNow(AccessibilityNodeInfo r, Rect out) {
        Search s = new Search();
        look(r, s, 0);
        if (s.player == null) out.setEmpty(); else out.set(s.player);
    }

    /** The same press as that of a screen reader. */
    boolean pressPick() { return picked != null && act(picked, AccessibilityNodeInfo.ACTION_CLICK); }

    /** Did something open? Then the selected part is gone or moved, a player was added, or another window is in front. */
    boolean pickChanged() {
        if (Can.sdk >= 33 && service != null) service.clearCache();
        AccessibilityNodeInfo r = root();
        if (r == null || r.getWindowId() != windowBefore) return true;
        if (!there(r, 0)) return true;
        Rect now = new Rect();
        playerNow(r, now);
        return !now.isEmpty() && (playerBefore.isEmpty() || far(now, playerBefore));
    }

    boolean click(float x, float y, boolean hold) {
        AccessibilityNodeInfo n = at(root(), Math.round(x), Math.round(y), 0);
        return n != null && act(n, hold ? AccessibilityNodeInfo.ACTION_LONG_CLICK : AccessibilityNodeInfo.ACTION_CLICK);
    }

    private int stopPage;

    /**
     * Taps Force stop in App info, or with confirm the confirmation. Only in Settings itself, and the first time only
     * if the name of the app is on that page, so we never stop another app. See CloseApp for what this returns.
     */
    int forceStop(String label, boolean confirm) {
        AccessibilityNodeInfo r = root();
        if (r == null || r.getPackageName() == null) return CloseApp.NONE;
        String settings = settings();
        if (!r.getPackageName().toString().equals(settings)) return CloseApp.NONE;
        List<String> names = names(settings, new String[] {"force_stop"}, STOP);
        if (!confirm) {
            if (find(r, java.util.Collections.singletonList(App.plain(label)), 0) == null) return CloseApp.NONE;
            AccessibilityNodeInfo n = find(r, names, 0);
            if (n == null) return CloseApp.NONE;
            stopPage = r.getWindowId();
            if (!n.isEnabled()) return CloseApp.OFF;
            return act(n, AccessibilityNodeInfo.ACTION_CLICK) ? CloseApp.PRESSED : CloseApp.NONE;
        }
        if (r.getWindowId() == stopPage) return CloseApp.NONE;
        List<AccessibilityNodeInfo> ok = r.findAccessibilityNodeInfosByViewId("android:id/button1");
        AccessibilityNodeInfo n = ok == null || ok.isEmpty() ? null : ok.get(0);
        if (n == null) { names.addAll(names(settings, new String[] {"dlg_ok", "okay"}, new String[] {"OK", service.getString(android.R.string.ok)})); n = button(r, names, 0); }
        return n != null && act(n, AccessibilityNodeInfo.ACTION_CLICK) ? CloseApp.PRESSED : CloseApp.NONE;
    }

    private static final String[] STOP = {"Force stop", "Gedwongen stoppen", "Forcer l'arrêt", "Forzar detención", "Forzar cierre", "Beenden erzwingen", "Stopp erzwingen"};

    private String settings() {
        android.content.pm.ResolveInfo i = service.getPackageManager().resolveActivity(new android.content.Intent(android.provider.Settings.ACTION_SETTINGS), 0);
        return i == null ? "com.android.settings" : i.activityInfo.packageName;
    }

    /** What Settings calls this button on this device, in the language of the device; otherwise the names we know. */
    private List<String> names(String pkg, String[] ids, String[] known) {
        List<String> l = new java.util.ArrayList<String>();
        try {
            android.content.res.Resources r = service.getPackageManager().getResourcesForApplication(pkg);
            for (String id : ids) { int n = r.getIdentifier(id, "string", pkg); if (n != 0) l.add(App.plain(r.getString(n))); }
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException e) { /* then the known names */ }
        for (String k : known) l.add(App.plain(k));
        return l;
    }

    private static boolean says(AccessibilityNodeInfo n, List<String> names) {
        return n.getText() != null && names.contains(App.plain(n.getText().toString())) || n.getContentDescription() != null && names.contains(App.plain(n.getContentDescription().toString()));
    }

    private static AccessibilityNodeInfo find(AccessibilityNodeInfo n, List<String> names, int deep) {
        if (n == null || deep > DEEP) return null;
        if (says(n, names)) return n;
        for (int i = 0; i < n.getChildCount(); i++) { AccessibilityNodeInfo f = find(n.getChild(i), names, deep + 1); if (f != null) return f; }
        return null;
    }

    /**
     * Like find, but only something you can tap: the title of the question sometimes has the same name as the button.
     */
    private static AccessibilityNodeInfo button(AccessibilityNodeInfo n, List<String> names, int deep) {
        if (n == null || deep > DEEP) return null;
        if (n.isClickable() && says(n, names)) return n;
        for (int i = 0; i < n.getChildCount(); i++) { AccessibilityNodeInfo f = button(n.getChild(i), names, deep + 1); if (f != null) return f; }
        return null;
    }

    static final int NO_BUTTON = 0, PRESSED = 1, HIDDEN = 2;
    private static final String[] FULL = {"fullscreen", "volledigscherm", "pleinécran", "pantallacompleta", "vollbild"};
    /** You have to tap here to see the buttons of the player, after HIDDEN. */
    final Rect player = new Rect();
    /** For the report, without anything from the app itself. */
    String seen = "";

    /** Where the button is, after PRESSED. */
    final Rect button = new Rect();
    private AccessibilityNodeInfo full;
    private String word = "", oldWord;
    private final Rect film = new Rect(), oldFilm = new Rect(), oldButton = new Rect();

    /**
     * Looks for the full screen button of the video player in front, if the app has one. HIDDEN: there is a player
     * without buttons, they usually come after a tap on the image.
     */
    int fullScreen() {
        seen = "no window";
        full = null;
        word = "";
        film.setEmpty();
        // Android keeps what we read earlier; the buttons of a player come and go without us hearing about it.
        if (Can.sdk >= 33 && service != null) service.clearCache();
        AccessibilityNodeInfo r = root();
        if (r == null || r.getPackageName() == null || r.getPackageName().toString().equals("com.android.systemui")) return NO_BUTTON;
        Search s = new Search();
        look(r, s, 0);
        Rect all = bounds(r);
        film.set(s.player != null ? s.player : all);
        full = s.both != null ? s.both : s.byName != null ? s.byName : s.byId;
        seen = s.buttons + " buttons, player " + (s.player == null ? "none" : s.player.width() + "x" + s.player.height()) + " in " + all.width() + "x" + all.height() + ", controls " + s.controls;
        if (full != null) {
            word = name(full);
            button.set(bounds(full));
            seen += ", button by " + (s.both != null ? "both" : s.byName != null ? "name" : "id") + " at " + button.centerX() + "," + button.centerY() + " " + button.width() + "x" + button.height();
            return PRESSED;
        }
        // Buttons without the one for full screen: they are just coming or going. A tap on the image helps then too.
        if (s.controls && s.player == null) return NO_BUTTON;
        // Without a player, only if there is almost nothing to choose: on an ordinary page, a tap would open something.
        if (s.player == null && (s.buttons > 3 || all.width() < width * .9f || all.height() < height * .9f)) return NO_BUTTON;
        player.set(film);
        return HIDDEN;
    }

    /** Presses the button that was found, through the accessibility route. */
    boolean pressFull() { return full != null && (full.performAction(AccessibilityNodeInfo.ACTION_CLICK) || act(full, AccessibilityNodeInfo.ACTION_CLICK)); }

    /** What it looked like just before our press. */
    void rememberFull() {
        oldWord = word;
        oldFilm.set(film);
        oldButton.set(button);
    }

    /** Has anything changed since rememberFull? The player became bigger or smaller, or the button has another name or is elsewhere. */
    boolean fullChanged() {
        if (!film.isEmpty() && far(film, oldFilm)) return true;
        return full != null && (!word.equals(oldWord) || far(button, oldButton));
    }

    private boolean far(Rect a, Rect b) {
        int most = Math.max(8, width / 50);
        return Math.abs(a.left - b.left) > most || Math.abs(a.top - b.top) > most || Math.abs(a.right - b.right) > most || Math.abs(a.bottom - b.bottom) > most;
    }

    private static final class Search { AccessibilityNodeInfo both, byId, byName; Rect player; int buttons; boolean controls; }

    /** What the button is called, or otherwise the picture in it. */
    private static String name(AccessibilityNodeInfo n) {
        String name = plain(n.getContentDescription());
        if (name.isEmpty()) name = plain(n.getText());
        for (int i = 0; name.isEmpty() && i < n.getChildCount(); i++) { AccessibilityNodeInfo c = n.getChild(i); if (c != null) name = plain(c.getContentDescription()); }
        return name;
    }

    private void look(AccessibilityNodeInfo n, Search s, int deep) {
        if (n == null || deep > DEEP || !n.isVisibleToUser()) return;
        String id = n.getViewIdResourceName() == null ? "" : n.getViewIdResourceName();
        id = id.substring(id.indexOf('/') + 1).toLowerCase(java.util.Locale.ROOT).replace("_", "");
        String name = plain(n.getContentDescription());
        if (name.isEmpty()) name = plain(n.getText());
        Rect b = bounds(n);
        if (n.isClickable()) {
            s.buttons++;
            if (b.width() <= width * .2f && b.height() <= height * .2f) { // anything bigger is not a button, but for example a video with that word in the title
                name = name(n);
                boolean says = false, is = id.contains("fullscreen");
                if (name.length() <= 40) for (String f : FULL) says |= name.contains(f);
                if (is && says && s.both == null) s.both = n;
                if (is && s.byId == null) s.byId = n;
                if (says && s.byName == null) s.byName = n;
            }
            if (id.contains("playpause") || id.equals("exoplay") || id.equals("exopause") || name.startsWith("pauze") || name.startsWith("pause") || name.startsWith("pausa")) s.controls = true;
        }
        if (id.contains("player") && !id.contains("mini") && !id.contains("inline") && !id.contains("preview")
                && b.width() * (long) b.height() >= width * (long) height / 4 && s.player == null) s.player = b;
        for (int i = 0; i < n.getChildCount(); i++) look(n.getChild(i), s, deep + 1);
    }

    private static String plain(CharSequence c) { return c == null ? "" : c.toString().toLowerCase(java.util.Locale.ROOT).replaceAll("[\\s\\u00a0-]", ""); }

    /** One step further or back in the list below the mouse. */
    boolean scroll(float x, float y, boolean on) {
        AccessibilityNodeInfo n = at(root(), Math.round(x), Math.round(y), 0);
        return n != null && act(n, on ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
    }

    /** The smallest part below this point. */
    private static AccessibilityNodeInfo at(AccessibilityNodeInfo n, int x, int y, int deep) {
        if (n == null || deep > DEEP || !n.isVisibleToUser() || !bounds(n).contains(x, y)) return null;
        for (int i = n.getChildCount() - 1; i >= 0; i--) {
            AccessibilityNodeInfo c = at(n.getChild(i), x, y, deep + 1);
            if (c != null) return c;
        }
        return n;
    }

    /** This part, or the first one around it that can do this. */
    @SuppressWarnings("deprecation")
    private static boolean act(AccessibilityNodeInfo n, int action) {
        for (int i = 0; n != null && i < DEEP; i++, n = n.getParent()) {
            if ((n.getActions() & action) != 0 && n.performAction(action)) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- typing

    /** The selected text field, or null. */
    AccessibilityNodeInfo field() {
        AccessibilityNodeInfo f = focus(root());
        return f != null && f.isEditable() ? f : null;
    }

    private String text(AccessibilityNodeInfo f) {
        if (f.isPassword()) {
            if (!f.equals(secretField)) { secretField = f; secret = ""; }
            return secret;
        }
        f.refresh();
        return f.getText() == null || f.isShowingHintText() ? "" : f.getText().toString();
    }

    boolean type(int erase, String add) {
        AccessibilityNodeInfo f = field();
        if (f == null) return false;
        String old = text(f);
        int to = f.isPassword() || f.getTextSelectionEnd() < 0 ? old.length() : Math.min(old.length(), f.getTextSelectionEnd());
        int from = f.isPassword() || f.getTextSelectionStart() < 0 ? to : Math.min(to, f.getTextSelectionStart());
        // If text is selected, the first letter or erasing replaces it, as with any keyboard.
        if (from == to || erase > 1) from = Math.max(0, from - erase);
        if (from > 0 && from < old.length() && Character.isLowSurrogate(old.charAt(from))) from--;
        String now = old.substring(0, from) + add + old.substring(to);
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, now);
        if (!f.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) return false;
        if (f.isPassword()) secret = now;
        else caret(f, from + add.length());
        return true;
    }

    boolean move(int d) {
        AccessibilityNodeInfo f = field();
        if (f == null || f.isPassword()) return false;
        int max = text(f).length(), at = f.getTextSelectionEnd() < 0 ? max : f.getTextSelectionEnd();
        return caret(f, Math.max(0, Math.min(max, at + d)));
    }

    private static boolean caret(AccessibilityNodeInfo f, int at) {
        Bundle b = new Bundle();
        b.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, at);
        b.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, at);
        return f.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, b);
    }

    /** Exists from Android 11 on. */
    boolean enter() {
        AccessibilityNodeInfo f = Can.sdk >= 30 ? field() : null;
        return f != null && f.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
    }
}
