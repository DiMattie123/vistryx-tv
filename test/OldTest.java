// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;
import org.junit.*;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;

/** Everything of TvTest on Android 8, 10 and 12, and what only works differently there. */
@Config(sdk = {26, 29, 31}, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi")
public class OldTest extends TvTest {
    int V;

    /** We only recognise a DeX display without Samsung's category from Android 13 on; older DeX always has that category. */
    @Override @Test @Config(sdk = 34) public void learnsNewDex() { }
    @Override @Test @Config(sdk = 34) public void remembersNewDex() { }
    /**
     * Following the joystick in other apps is only possible from Android 14 on; typing and clicking:
     * othersThroughNodes.
     */
    @Override @Test @Config(sdk = 34) public void mouseAndKeyboardInOtherApps() { }
    @Override @Test @Config(sdk = 34) public void buttonsInOtherApps() { }

    @Before public void rules() { V = android.os.Build.VERSION.SDK_INT; Can.sdk = V; Can.sim = false; Can.second = V >= 28; if (V < 30) ShadowSettings.setCanDrawOverlays(true); }

    static AccessibilityNodeInfo node(Rect r, int actions, boolean editable) {
        AccessibilityNodeInfo n = AccessibilityNodeInfo.obtain(); n.setBoundsInScreen(r); n.setVisibleToUser(true); n.setEnabled(true); n.setEditable(editable); n.setFocusable(true);
        for (int i = 0; i < 24; i++) if ((actions & 1 << i) != 0) n.addAction(1 << i);
        return n;
    }
    public static class Old extends DexHomeService {
        AccessibilityNodeInfo root, focus, next;
        @Override public AccessibilityNodeInfo getRootInActiveWindow() { return root; }
    }

    /** Arrows, clicking, scrolling and typing in another app through the buttons and fields of that app. */
    @Test @Config(shadows = TvTest.ShDex.class) public void othersThroughNodes() throws Exception { Ports.take();
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Remote.resetPauseForTest();
        final Old s = Robolectric.buildService(Old.class).create().get();
        s.nodes = new Nodes(s) {
            @Override AccessibilityNodeInfo focus(AccessibilityNodeInfo r) { return r == null ? null : s.focus; }
            @Override AccessibilityNodeInfo next(AccessibilityNodeInfo f, int way) { return way == View.FOCUS_DOWN ? s.next : null; }
        };
        s.onServiceConnected(); run(5000);
        AccessibilityNodeInfo root = node(new Rect(0, 0, 1920, 1080), AccessibilityNodeInfo.ACTION_SCROLL_FORWARD | AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, false);
        final AccessibilityNodeInfo button = node(new Rect(800, 400, 1300, 700), AccessibilityNodeInfo.ACTION_CLICK | AccessibilityNodeInfo.ACTION_LONG_CLICK, false), field = node(new Rect(0, 0, 400, 100), AccessibilityNodeInfo.ACTION_SET_TEXT, true);
        shadowOf(root).addChild(button); shadowOf(root).addChild(field); s.root = root;
        if (V >= 30) {
            android.view.accessibility.AccessibilityWindowInfo w = android.view.accessibility.AccessibilityWindowInfo.obtain(); ShadowAccessibilityWindowInfo sw = shadowOf(w); sw.setType(1); sw.setFocused(true); sw.setRoot(root);
            shadowOf(s).setWindowsOnDisplay(dex, Collections.singletonList(w));
        }
        new Store(ctx).remote(true); DexHomeService.refresh(); final Phone p = new Phone(); dimattie123.vistryx.remote.PhoneForTest ph = new dimattie123.vistryx.remote.PhoneForTest(ctx, p); ph.open("127.0.0.1", DexHomeService.remote().port());
        wait("pincode", new Ok() { public boolean yes() { return p.has("pin 0"); } });
        ph.send("pin " + ((android.widget.TextView) ((android.widget.LinearLayout) s.pinForTest()).getChildAt(1)).getText().toString().replace(" ", ""));
        // the phone hears what is possible here
        final String[] does = {null}; wait("does", new Ok() { public boolean yes() { synchronized (p.got) { for (String x : p.got) if (x.startsWith("does ")) does[0] = x; } return does[0] != null; } });
        assertFalse(does[0], does[0].contains("arrows")); assertEquals(does[0], V >= 30, does[0].contains("touch ")); assertEquals(does[0], V >= 30, does[0].contains("enter ")); assertTrue(does[0], does[0].contains("pointer ") && does[0].contains(" model="));
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.chrome", "t.chrome.Main");
        s.focus = field; s.next = button;
        ph.send("b down"); did("omlaag", button, AccessibilityNodeInfo.ACTION_FOCUS); s.focus = button;
        ph.send("b ok"); did("OK", button, AccessibilityNodeInfo.ACTION_CLICK); ph.send("b menu"); did("lang", button, AccessibilityNodeInfo.ACTION_LONG_CLICK);
        ph.send("b up"); did("geen knop meer: scrollen", root, AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        int clicks = Collections.frequency(shadowOf(button).getPerformedActions(), AccessibilityNodeInfo.ACTION_CLICK);
        ph.send("c"); final ShadowAccessibilityService sh = shadowOf(s);
        if (V >= 30) wait("tik", new Ok() { public boolean yes() { return sh.getGesturesDispatched().size() == 1; } });
        else { final int was = clicks; wait("klik", new Ok() { public boolean yes() { return Collections.frequency(shadowOf(button).getPerformedActions(), AccessibilityNodeInfo.ACTION_CLICK) > was; } }); assertEquals(0, sh.getGesturesDispatched().size()); ph.send("s 0 -0.3"); did("scrollen", root, AccessibilityNodeInfo.ACTION_SCROLL_FORWARD); }
        // typing
        s.focus = field; event(s, AccessibilityEvent.TYPE_VIEW_FOCUSED, "t.chrome", "android.widget.EditText"); wait("tekstveld", new Ok() { public boolean yes() { return p.has("field 1"); } });
        shadowOf(field).setOnPerformActionListener(new ShadowAccessibilityNodeInfo.OnPerformActionListener() { @Override public boolean onPerformAccessibilityAction(int act, Bundle b) {
            if (act == AccessibilityNodeInfo.ACTION_SET_TEXT) { field.setText(b.getCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE)); return true; }
            if (act == AccessibilityNodeInfo.ACTION_SET_SELECTION) { field.setTextSelection(b.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT), b.getInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT)); return true; }
            return true; } });
        ph.send("t 0 vrt nwz"); ph.send("t 1 s"); wait("tekst", new Ok() { public boolean yes() { return "vrt nws".contentEquals(String.valueOf(field.getText())); } });
        // password: we never get the text back and don't show it
        field.setText("•••"); field.setPassword(true); s.focus = button; event(s, AccessibilityEvent.TYPE_VIEW_FOCUSED, "t.chrome", "android.widget.Button"); s.focus = field; event(s, AccessibilityEvent.TYPE_VIEW_FOCUSED, "t.chrome", "android.widget.EditText");
        wait("wachtwoord", new Ok() { public boolean yes() { return p.has("field 3"); } }); ph.send("t 0 ab"); ph.send("t 1 c"); wait("geheim", new Ok() { public boolean yes() { return "ac".contentEquals(String.valueOf(field.getText())); } });
        ph.close(); s.onDestroy(); dex = -1;
    }
    void did(String what, final AccessibilityNodeInfo n, final int action) throws Exception { wait(what, new Ok() { public boolean yes() { return shadowOf(n).getPerformedActions().contains(action); } }); }

    /** Without "Appear on top" nothing breaks, and the phone hears that the pointer is not visible. */
    @Test @Config(sdk = 29, shadows = TvTest.ShDex.class) public void withoutOverlay() throws Exception {
        ShadowSettings.setCanDrawOverlays(false); assertFalse(Can.layers(ctx)); assertFalse(Can.does(ctx), Can.does(ctx).contains("pointer"));
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); DexHomeService s = service(); event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.chrome", "t.chrome.Main"); s.onDestroy(); dex = -1;
        String t = setup(); assertTrue(t, t.contains("Weergeven over andere apps") && t.contains("Toestemming geven")); ShadowSettings.setCanDrawOverlays(true); assertTrue(setup().contains("Weergeven over andere apps  ✓"));
    }

    @Test public void saysWhatWorks() {
        String t = setup(); assertTrue(t, t.contains("Wat werkt op dit toestel")); assertTrue(t.contains("✕  Joystick als muis in andere apps")); assertEquals(V < 30, t.contains("Enter bestaat hier niet"));
        assertFalse(t, t.contains("Allow restricted")); assertTrue(Report.text(ctx).contains("does "));
    }
}
