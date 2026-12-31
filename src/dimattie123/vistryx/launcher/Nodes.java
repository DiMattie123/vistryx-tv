// Gemaakt door DiMattie123 · © 2026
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
 * Andere apps bedienen op Android 8 tot 12, langs de knoppen en velden die een app zelf aan hulpdiensten aanduidt.
 * Nieuwere toestellen gebruiken hiervan enkel forceStop, om een app te sluiten, en fullScreen, als je op je gsm op die knop drukt.
 */
class Nodes {
    private static final int DEEP = 60;
    private final AccessibilityService service;
    private int display = -1, width, height;
    /** Van een wachtwoordveld krijgen we de tekst niet terug, dus onthouden we zelf wat we er net in typten. */
    private AccessibilityNodeInfo secretField;
    private String secret = "";

    Nodes(AccessibilityService s) { service = s; }

    void screen(int display, int width, int height) {
        this.display = display;
        this.width = width;
        this.height = height;
    }

    /** De app vooraan op het DeX-scherm. */
    AccessibilityNodeInfo root() {
        if (Can.sdk >= 30 && display >= 0) {
            SparseArray<List<AccessibilityWindowInfo>> all = service.getWindowsOnAllDisplays();
            List<AccessibilityWindowInfo> here = all == null ? null : all.get(display);
            if (here != null) {
                AccessibilityWindowInfo best = null;
                for (AccessibilityWindowInfo w : here) {
                    if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                    if (w.isFocused()) { best = w; break; }
                    if (best == null) best = w; // de bovenste komt eerst
                }
                return best == null ? null : best.getRoot();
            }
        }
        AccessibilityNodeInfo r = service.getRootInActiveWindow();
        if (r == null || display <= 0) return r;
        // Android 9 en 10 zeggen niet op welk scherm dit staat. Groter dan de tv betekent: het staat op het toestel zelf.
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

    /** Naar de volgende knop in deze richting (View.FOCUS_...), of scrollen als er geen meer is. */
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

    /** Op wat nu gekozen is. */
    boolean press(boolean hold) {
        AccessibilityNodeInfo f = focus(root());
        return f != null && act(f, hold ? AccessibilityNodeInfo.ACTION_LONG_CLICK : AccessibilityNodeInfo.ACTION_CLICK);
    }

    /** Wat YouTube het laatst als gekozen meldde. */
    AccessibilityNodeInfo lastFocus;
    /** Waarop we tikken, na choose. */
    final Rect pick = new Rect();
    /** Voor het rapport, zonder iets uit de app zelf. */
    String about = "";
    private AccessibilityNodeInfo picked;
    private final Rect pickedAt = new Rect(), playerBefore = new Rect();
    private int windowBefore, pickedWords;

    /** Staat hetzelfde stuk er nog, met dezelfde tekst? We onthouden enkel een getal, niet de tekst. */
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

    /** Zoekt wat nu gekozen is. Geeft null als we daarop kunnen tikken, en anders voor het rapport waarom niet. */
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
        // Zo groot is geen video in een lijst maar de hele pagina: daar zou een tik iets anders raken.
        if (at.width() >= width * .9f && at.height() >= height * .8f) return "chosen item is the whole page, " + size;
        // Soms is een doos rond de video gekozen: dan tikken we op het grootste stuk erin waarop dat kan.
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

    /** Dezelfde druk als die van een schermlezer. */
    boolean pressPick() { return picked != null && act(picked, AccessibilityNodeInfo.ACTION_CLICK); }

    /** Opende er iets? Het gekozen stuk is dan weg of verschoven, er kwam een speler bij, of er staat een ander venster vooraan. */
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
     * Tikt op Gedwongen stoppen bij App-info, of met confirm op de bevestiging. Enkel in Instellingen zelf, en de eerste keer enkel
     * als de naam van de app op die pagina staat, zodat we nooit een andere app stoppen. Zie CloseApp voor wat dit teruggeeft.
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

    /** Hoe Instellingen deze knop op dit toestel noemt, in de taal van het toestel; anders de namen die we kennen. */
    private List<String> names(String pkg, String[] ids, String[] known) {
        List<String> l = new java.util.ArrayList<String>();
        try {
            android.content.res.Resources r = service.getPackageManager().getResourcesForApplication(pkg);
            for (String id : ids) { int n = r.getIdentifier(id, "string", pkg); if (n != 0) l.add(App.plain(r.getString(n))); }
        } catch (android.content.pm.PackageManager.NameNotFoundException | RuntimeException e) { /* dan de bekende namen */ }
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

    /** Zoals find, maar enkel iets waarop je kan tikken: de titel van de vraag heet soms net als de knop. */
    private static AccessibilityNodeInfo button(AccessibilityNodeInfo n, List<String> names, int deep) {
        if (n == null || deep > DEEP) return null;
        if (n.isClickable() && says(n, names)) return n;
        for (int i = 0; i < n.getChildCount(); i++) { AccessibilityNodeInfo f = button(n.getChild(i), names, deep + 1); if (f != null) return f; }
        return null;
    }

    static final int NO_BUTTON = 0, PRESSED = 1, HIDDEN = 2;
    private static final String[] FULL = {"fullscreen", "volledigscherm", "pleinécran", "pantallacompleta", "vollbild"};
    /** Hier moet je tikken om de knoppen van de speler te zien, na HIDDEN. */
    final Rect player = new Rect();
    /** Voor het rapport, zonder iets uit de app zelf. */
    String seen = "";

    /** Waar de knop staat, na PRESSED. */
    final Rect button = new Rect();
    private AccessibilityNodeInfo full;
    private String word = "", oldWord;
    private final Rect film = new Rect(), oldFilm = new Rect(), oldButton = new Rect();

    /**
     * Zoekt de knop voor volledig scherm van de videospeler vooraan, als de app er een heeft. HIDDEN: er staat een speler
     * zonder knoppen, die komen meestal na een tik op het beeld.
     */
    int fullScreen() {
        seen = "no window";
        full = null;
        word = "";
        film.setEmpty();
        // Android bewaart wat we eerder lazen; de knoppen van een speler komen en gaan zonder dat we dat horen.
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
        // Knoppen zonder die voor volledig scherm: ze komen of gaan net. Ook dan helpt een tik op het beeld.
        if (s.controls && s.player == null) return NO_BUTTON;
        // Zonder speler enkel als er bijna niets te kiezen valt: op een gewone pagina zou een tik iets openen.
        if (s.player == null && (s.buttons > 3 || all.width() < width * .9f || all.height() < height * .9f)) return NO_BUTTON;
        player.set(film);
        return HIDDEN;
    }

    /** Drukt op de gevonden knop langs de weg voor hulpdiensten. */
    boolean pressFull() { return full != null && (full.performAction(AccessibilityNodeInfo.ACTION_CLICK) || act(full, AccessibilityNodeInfo.ACTION_CLICK)); }

    /** Hoe het er vlak voor onze druk uitzag. */
    void rememberFull() {
        oldWord = word;
        oldFilm.set(film);
        oldButton.set(button);
    }

    /** Is er sinds rememberFull iets veranderd? De speler werd groter of kleiner, of de knop heet anders of staat elders. */
    boolean fullChanged() {
        if (!film.isEmpty() && far(film, oldFilm)) return true;
        return full != null && (!word.equals(oldWord) || far(button, oldButton));
    }

    private boolean far(Rect a, Rect b) {
        int most = Math.max(8, width / 50);
        return Math.abs(a.left - b.left) > most || Math.abs(a.top - b.top) > most || Math.abs(a.right - b.right) > most || Math.abs(a.bottom - b.bottom) > most;
    }

    private static final class Search { AccessibilityNodeInfo both, byId, byName; Rect player; int buttons; boolean controls; }

    /** Hoe de knop heet, of anders het plaatje erin. */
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
            if (b.width() <= width * .2f && b.height() <= height * .2f) { // iets groters is geen knop, maar bijvoorbeeld een video met dat woord in de titel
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

    /** Een stap verder of terug in de lijst onder de muis. */
    boolean scroll(float x, float y, boolean on) {
        AccessibilityNodeInfo n = at(root(), Math.round(x), Math.round(y), 0);
        return n != null && act(n, on ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
    }

    /** Het kleinste onderdeel onder dit punt. */
    private static AccessibilityNodeInfo at(AccessibilityNodeInfo n, int x, int y, int deep) {
        if (n == null || deep > DEEP || !n.isVisibleToUser() || !bounds(n).contains(x, y)) return null;
        for (int i = n.getChildCount() - 1; i >= 0; i--) {
            AccessibilityNodeInfo c = at(n.getChild(i), x, y, deep + 1);
            if (c != null) return c;
        }
        return n;
    }

    /** Dit onderdeel, of het eerste eromheen dat dit kan. */
    @SuppressWarnings("deprecation")
    private static boolean act(AccessibilityNodeInfo n, int action) {
        for (int i = 0; n != null && i < DEEP; i++, n = n.getParent()) {
            if ((n.getActions() & action) != 0 && n.performAction(action)) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- typen

    /** Het gekozen tekstveld, of null. */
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
        // Is er tekst geselecteerd, dan vervangt de eerste letter of het wissen die, zoals bij elk toetsenbord.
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

    /** Bestaat vanaf Android 11. */
    boolean enter() {
        AccessibilityNodeInfo f = Can.sdk >= 30 ? field() : null;
        return f != null && f.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
    }
}
