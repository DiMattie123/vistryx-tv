// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static org.junit.Assert.*;

import dimattie123.vistryx.link.Link;
import dimattie123.vistryx.link.Pair;
import java.net.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;

/** Replays the attacks from the security check, with the real service and the real connection of the phone. On every Android version. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {26, 29, 31, 33, 34, 35, 36, 37}, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi", shadows = TvTest.ShDex.class)
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AttackTest {
    TvTest t; TvTest.RemoteFake s; Store st; TvTest.Phone p; dimattie123.vistryx.remote.PhoneAccess ph; int port;
    static final String ME = "00112233445566778899aabbccddeeff";

    @Before public void up() throws Exception {
        PortLock.take(); t = new TvTest(); t.up(); TvTest.realDevice(); TvTest.dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Remote.resetPauseForTest(); Remote.listener = null;
        s = Robolectric.buildService(TvTest.RemoteFake.class).create().get(); s.onServiceConnected(); t.run(5000);
        st = new Store(t.ctx); st.remote(true); DexHomeService.refresh(); port = DexHomeService.remote().port(); p = new TvTest.Phone(); ph = new dimattie123.vistryx.remote.PhoneAccess(t.ctx, p);
    }
    @After public void down() throws Exception { try { if (ph != null) ph.close(); if (s != null) s.onDestroy(); } finally { TvTest.dex = -1; Remote.resetPauseForTest(); PortLock.free(); } }

    void until(String what, final String has) throws Exception { TvTest.wait(what, new TvTest.Ok() { public boolean yes() { return p.has(has); } }); }
    String pin() { return s.pinForTest() == null ? null : ((android.widget.TextView) ((android.widget.LinearLayout) s.pinForTest()).getChildAt(1)).getText().toString().replace(" ", ""); }
    void pair() throws Exception { ph.open("127.0.0.1", port); until("pincode", "pin 0"); ph.send("pin " + pin()); until("verbonden", "can open"); }
    /** Reads until something other than a sign of life comes; the main thread keeps running meanwhile. */
    String next(final Link l) throws Exception {
        final String[] got = {null}; Thread w = new Thread() { @Override public void run() { try { do got[0] = l.read().text(); while (got[0].equals("o")); } catch (Exception e) { got[0] = "dicht"; } } }; w.start();
        TvTest.wait("antwoord", new TvTest.Ok() { public boolean yes() { return got[0] != null; } }); w.join(); return got[0];
    }
    Socket socket() throws Exception { Socket x = new Socket("127.0.0.1", port); x.setSoTimeout(9000); return x; }

    /** A tablet that hasn't proven itself yet gets no image, app or update onto the phone. */
    @Test public void early() throws Exception {
        for (final int type : new int[] {2, Link.APP, 4, 5}) {
            final ServerSocket fake = new ServerSocket(0);
            new Thread() { @Override public void run() {
                try { Socket x = fake.accept(); x.setSoTimeout(3000); Link l = Link.accept(x, new Link.Secrets() { public byte[] of(String id) { return null; } }); l.write(type, new byte[] {1, 2, 3, 4}); while (true) l.read(); } catch (Exception e) { }
            } }.start();
            p.got.clear(); ph.open("127.0.0.1", fake.getLocalPort()); until("afgebroken bij " + type, "mislukt"); t.run(300);
            for (String g : p.got) assertFalse(type + ": " + p.got, g.startsWith("video") || g.startsWith("update") || g.startsWith("app ") || g.startsWith("verbonden"));
            ph.close(); fake.close();
        }
        pair();
    }

    /** 1: a fake tablet says "don't know you", and then "ok". */
    @Test public void fakeTablet() throws Exception {
        pair(); final String before = ph.saved(); ph.close(); final int[] calls = {0}; final List<String> heard = Collections.synchronizedList(new ArrayList<String>());
        final ServerSocket fake = new ServerSocket(0);
        new Thread() { @Override public void run() {
            try { while (true) { Socket x = fake.accept(); calls[0]++; x.setSoTimeout(3000);
                try { Link l = Link.accept(x, new Link.Secrets() { public byte[] of(String id) { return null; } });
                    l.write("ok " + Link.hex(new byte[32]) + " aabb Nep"); l.write("pin"); l.write("pake " + new Pair(false, "000000", l).message()); l.write("ok " + Link.hex(new byte[32]) + " aabb Nep"); while (true) heard.add(l.read().text());
                } catch (Exception e) { x.close(); } } } catch (java.io.IOException e) { }
        } }.start();
        p.got.clear(); ph.at("127.0.0.1", fake.getLocalPort()); until("melding", "onbekend"); t.run(1500); Thread.sleep(500); t.run(100);
        assertEquals(1, calls[0]); assertFalse(p.got.toString(), p.got.toString().contains("verbonden")); assertEquals(before, ph.saved());
        // also if you pair again with the fake tablet yourself: "ok" without proof doesn't count
        p.got.clear(); dimattie123.vistryx.remote.PhoneAccess two = ph; two.open("127.0.0.1", fake.getLocalPort()); until("afgebroken", "mislukt"); assertFalse(p.got.toString().contains("verbonden")); assertEquals(before, ph.saved());
        fake.close(); p.got.clear(); ph.at("127.0.0.1", port); until("echte tablet werkt nog", "can open");
    }

    /** 2: someone in between passes everything on and wants to ride along. */
    @Test public void between() throws Exception {
        final ServerSocket mid = new ServerSocket(0); final List<String> seen = Collections.synchronizedList(new ArrayList<String>());
        new Thread() { @Override public void run() {
            try { Socket a = mid.accept(); final Link gsm = Link.accept(a, new Link.Secrets() { public byte[] of(String id) { return null; } }); final Link tab = Link.connect(socket(), ME, null);
                new Thread() { @Override public void run() { try { while (true) { String x = tab.read().text(); seen.add("tablet: " + x); gsm.write(x); } } catch (Exception e) { } } }.start();
                while (true) { String x = gsm.read().text(); seen.add("gsm: " + x); tab.write(x); }
            } catch (Exception e) { }
        } }.start();
        ph.open("127.0.0.1", mid.getLocalPort()); until("pincode", "pin 0"); String code = pin(); ph.send("pin " + code); until("geweigerd", "pin 2");
        assertFalse(p.got.toString().contains("verbonden")); assertEquals("", ph.saved()); assertTrue(st.phones().isEmpty()); assertFalse("pincode gelezen: " + seen, seen.toString().contains(code)); assertTrue(seen.toString().contains("pake")); mid.close();
    }

    /**
     * 3: guessing, with disconnecting after every attempt. At most three attempts before a pause comes, which gets
     * longer every time.
     */
    @Test public void guessing() throws Exception {
        Remote.listener = new Runnable() { public void run() { } }; // the worst case: the settings are open, so no limit on the number of PINs
        int tries = 0; long[] pauses = {30000, 60000, 300000, 300000};
        for (int round = 0; round < 4; round++) {
            int here = 0;
            for (int i = 0; i < 12; i++) {
                Socket x = socket(); Link l = Link.connect(x, String.format("%032x", tries * 100 + i + 1), null); l.write("hi gast"); String a = next(l);
                if (a.equals("wait") || a.equals("menu")) { x.close(); break; }
                assertEquals("pin", a); Pair g = new Pair(true, "12345x", l); l.write("pake " + g.message()); a = next(l); assertTrue(a, a.startsWith("pake ")); here++; tries++;
                if (i % 2 == 0) { x.close(); t.run(200); Thread.sleep(100); t.run(200); continue; } // disconnect without proof
                g.theirs(a.substring(5)); l.write("proof " + g.proof(true)); a = next(l); assertTrue(a, a.startsWith("no ") || a.equals("wait")); x.close(); t.run(200); Thread.sleep(100); t.run(200);
            }
            assertTrue("pogingen in ronde " + round + ": " + here, here <= 3); t.run((int) pauses[round] - 5000);
            Socket x = socket(); Link l = Link.connect(x, ME, null); l.write("hi gast"); assertEquals("nog in pauze, ronde " + round, "wait", next(l)); x.close(); t.run(6000); Thread.sleep(50);
        }
        assertTrue("" + tries, tries <= 12);
        pair(); Remote.listener = null; // the real phone can afterwards
    }

    /** 4: strangers take no places, and messages before pairing are not saved up. */
    @Test public void flood() throws Exception {
        pair(); List<Socket> open = new ArrayList<Socket>(); int alive = 0; for (int i = 0; i < 20; i++) open.add(socket()); Thread.sleep(400);
        for (Socket x : open) { x.setSoTimeout(60); try { if (x.getInputStream().read() >= 0) fail(); } catch (SocketTimeoutException e) { alive++; } catch (SocketException e) { } } assertTrue("" + alive, alive <= 2);
        for (Socket x : open) x.close(); Thread.sleep(200); t.run(100);
        final TvTest.Phone q = p; q.got.clear(); ph.send("b back"); final ShadowAccessibilityService sh = Shadows.shadowOf(s); TvTest.wait("gekoppelde gsm werkt", new TvTest.Ok() { public boolean yes() { return sh.getGlobalActionsPerformed().size() == 1; } });
        for (String bad : new String[] {"b home", "pin 123456", "update", "version 1", "update", "set picture 1 1", "pake kort", "proof " + Link.hex(new byte[32])}) { Link l = Link.connect(socket(), ME, null); l.write("hi gast"); assertEquals("pin", next(l)); l.write(bad); assertEquals(bad, "dicht", next(l)); t.run(100); Remote.resetPauseForTest(); }
        assertEquals(1, sh.getGlobalActionsPerformed().size());
        // after five PINs without success no more appear, unless the settings are open
        int shown = 0; for (int i = 0; i < 9; i++) { Socket x = socket(); Link l = Link.connect(x, ME, null); l.write("hi gast"); if (next(l).equals("pin")) shown++; x.close(); t.run(100); Thread.sleep(80); t.run(100); } assertEquals(5, shown);
    }

    /** The old way of pairing is refused, and an older tablet doesn't bring the phone back to the old way. */
    @Test public void oldWay() throws Exception {
        Socket x = socket(); java.io.DataOutputStream o = new java.io.DataOutputStream(x.getOutputStream()); o.writeInt(0x44585458); o.writeByte(0); o.write(new byte[32]); o.writeShort(91); o.write(new byte[91]); assertEquals(2, x.getInputStream().read()); assertEquals(-1, x.getInputStream().read()); x.close(); assertNull(s.pinForTest());
        final ServerSocket later = new ServerSocket(0); new Thread() { @Override public void run() { try { Socket y = later.accept(); y.getOutputStream().write(2); y.getOutputStream().flush(); Thread.sleep(300); y.close(); } catch (Exception e) { } } }.start();
        ph.open("127.0.0.1", later.getLocalPort()); until("gsm te oud", "mislukt"); assertTrue(p.got.toString(), p.got.toString().contains(dimattie123.vistryx.link.Language.t("remote.connect.versionsDiffer"))); later.close(); p.got.clear();
        final ServerSocket old = new ServerSocket(0); final int[] calls = {0}; final List<Integer> modes = Collections.synchronizedList(new ArrayList<Integer>());
        new Thread() { @Override public void run() { try { while (true) { Socket y = old.accept(); calls[0]++; java.io.DataInputStream d = new java.io.DataInputStream(y.getInputStream()); d.readInt(); modes.add(d.readUnsignedByte()); d.readFully(new byte[32]); d.readFully(new byte[d.readUnsignedShort()]); y.close(); } } catch (java.io.IOException e) { } } }.start();
        ph.open("127.0.0.1", old.getLocalPort()); until("te oud", "mislukt"); Thread.sleep(600); t.run(600); assertEquals(2, calls[0]); assertEquals("[4, 2]", modes.toString()); assertTrue(p.got.toString(), p.got.toString().contains(dimattie123.vistryx.link.Language.t("remote.connect.versionsDiffer"))); old.close();
    }

    /** Apps up to beta-22 use Dutch words in their keys. An old phone with this tablet, and this phone with an old tablet: both pair and come back without a PIN. */
    @Test public void olderApps() throws Exception {
        Link l = Link.connectOld(socket(), ME, null); l.write("hi oud"); assertEquals("pin", next(l)); Pair g = new Pair(true, pin(), l); l.write("pake " + g.message()); g.theirs(next(l).substring(5)); l.write("proof " + g.proof(true));
        String ok = next(l); assertTrue(ok, ok.startsWith("ok ") && g.proves(false, ok.split(" ")[1])); assertEquals(Link.hex(g.secret()), Link.hex(st.phoneSecret(ME)));
        l = Link.connectOld(socket(), ME, g.secret()); l.write("hi oud"); assertEquals("ok", next(l)); l = Link.connect(socket(), ME, g.secret()); l.write("hi bijgewerkt"); assertEquals("ok", next(l)); // also after the phone was updated
        // an old tablet: hangs up on a greeting it doesn't know, and passes everything else on to the real one
        final ServerSocket old = new ServerSocket(0); final List<Integer> modes = Collections.synchronizedList(new ArrayList<Integer>());
        new Thread() { @Override public void run() { try { while (true) { Socket y = old.accept(); byte[] b = new byte[5]; new java.io.DataInputStream(y.getInputStream()).readFully(b); modes.add((int) b[4]); if (b[4] > 2) { y.close(); continue; }
            Socket z = new Socket("127.0.0.1", port); z.getOutputStream().write(b); pump(y, z); pump(z, y); } } catch (java.io.IOException e) { } } }.start();
        ph.open("127.0.0.1", old.getLocalPort()); until("pincode", "pin 0"); ph.send("pin " + pin()); until("verbonden", "can open"); assertEquals("[4, 2]", modes.toString()); String saved = ph.saved(); assertFalse(saved.isEmpty());
        ph.close(); t.run(300); p.got.clear(); modes.clear(); ph.again(); until("terug", "can open"); assertEquals("[3, 1]", modes.toString()); assertFalse(p.has("pin 0")); assertEquals(saved, ph.saved());
        ph.close(); t.run(300); p.got.clear(); ph.at("127.0.0.1", port); until("tablet bijgewerkt", "can open"); assertFalse(p.has("pin 0")); assertEquals(saved, ph.saved()); old.close();
    }
    static void pump(final Socket from, final Socket to) { new Thread() { @Override public void run() { try { byte[] b = new byte[4096]; for (int n; (n = from.getInputStream().read(b)) > 0; ) to.getOutputStream().write(b, 0, n); } catch (java.io.IOException e) { } try { from.close(); to.close(); } catch (java.io.IOException e) { } } }.start(); }

    /** Pair by itself: wrong PIN, changed messages and messages bounced back, on both sides. */
    @Test public void proofs() throws Exception {
        final ServerSocket h = new ServerSocket(0); final Link[] tab = {null};
        Thread w = new Thread() { @Override public void run() { try { tab[0] = Link.accept(h.accept(), new Link.Secrets() { public byte[] of(String id) { return null; } }); } catch (Exception e) { throw new RuntimeException(e); } } }; w.start(); Link gsm = Link.connect(new Socket("127.0.0.1", h.getLocalPort()), ME, null); w.join(); h.close();
        for (int kind = 0; kind < 5; kind++) {
            Pair a = new Pair(true, "123456", gsm), b = new Pair(false, kind == 1 ? "123457" : "123456", tab[0]); String toB = a.message(), toA = b.message();
            if (kind == 2) { toB = new Pair(true, "123456", gsm).message(); } if (kind == 3) { toA = new Pair(false, "123456", tab[0]).message(); } if (kind == 4) { toA = a.message(); toB = b.message(); }
            boolean same; b.theirs(toB); a.theirs(toA); same = Arrays.equals(a.secret(), b.secret()); assertEquals("soort " + kind, kind == 0, same); assertEquals(kind == 0, b.proves(true, a.proof(true))); assertEquals(kind == 0, a.proves(false, b.proof(false)));
            assertFalse(a.proves(false, a.proof(true))); assertFalse(b.proves(true, b.proof(false))); assertFalse(a.proves(false, "")); assertFalse(a.proves(false, a.secret().length + ""));
            try { a.theirs(toA); fail(); } catch (java.security.GeneralSecurityException e) { }
        }
        for (String bad : new String[] {"", "zz", Link.hex(new byte[31]), new String(new char[64]).replace('\0', 'f')}) try { new Pair(true, "1", gsm).theirs(bad); fail(bad); } catch (java.security.GeneralSecurityException e) { }
    }


    /** Secrets of paired phones are kept apart, not with what goes into the backup. */
    @Test public void secretsApart() throws Exception {
        pair(); assertEquals(1, st.phones().size()); android.content.SharedPreferences o = t.ctx.getSharedPreferences("tv", 0), n = t.ctx.getSharedPreferences("private", 0);
        for (String k : new String[] {"phones", "tabletId"}) { assertFalse(k, o.contains(k)); assertTrue(k, n.contains(k)); }
    }
}
