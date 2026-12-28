// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static org.junit.Assert.*;

import be.dextv.link.Link;
import be.dextv.link.Pair;
import java.net.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;

/** Speelt de aanvallen uit de veiligheidscontrole na, met de echte dienst en de echte verbinding van de gsm. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi", shadows = TvTest.ShDex.class)
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AttackTest {
    TvTest t; TvTest.RemoteFake s; Store st; TvTest.Phone p; be.dextv.remote.PhoneForTest ph; int port;
    static final String ME = "00112233445566778899aabbccddeeff";

    @Before public void up() throws Exception {
        t = new TvTest(); t.up(); TvTest.dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Remote.resetPauseForTest(); Remote.listener = null;
        s = Robolectric.buildService(TvTest.RemoteFake.class).create().get(); s.onServiceConnected(); t.run(5000);
        st = new Store(t.ctx); st.remote(true); DexHomeService.refresh(); port = DexHomeService.remote().port(); p = new TvTest.Phone(); ph = new be.dextv.remote.PhoneForTest(t.ctx, p);
    }
    @After public void down() { ph.close(); s.onDestroy(); TvTest.dex = -1; Remote.resetPauseForTest(); }

    void until(String what, final String has) throws Exception { TvTest.wait(what, new TvTest.Ok() { public boolean yes() { return p.has(has); } }); }
    String pin() { return s.pinForTest() == null ? null : ((android.widget.TextView) ((android.widget.LinearLayout) s.pinForTest()).getChildAt(1)).getText().toString().replace(" ", ""); }
    void pair() throws Exception { ph.open("127.0.0.1", port); until("pincode", "pin 0"); ph.send("pin " + pin()); until("verbonden", "can open"); }
    /** Leest tot er iets anders dan een levensteken komt; de hoofdthread loopt intussen verder. */
    String next(final Link l) throws Exception {
        final String[] got = {null}; Thread w = new Thread() { @Override public void run() { try { do got[0] = l.read().text(); while (got[0].equals("o")); } catch (Exception e) { got[0] = "dicht"; } } }; w.start();
        TvTest.wait("antwoord", new TvTest.Ok() { public boolean yes() { return got[0] != null; } }); w.join(); return got[0];
    }
    Socket socket() throws Exception { Socket x = new Socket("127.0.0.1", port); x.setSoTimeout(9000); return x; }

    /** Een tablet die zich nog niet bewees, krijgt geen beeld, app of update op de gsm. */
    @Test public void early() throws Exception {
        for (final int type : new int[] {Link.IMAGE, Link.APP, Link.VIDEO, Link.UPDATE}) {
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

    /** 1: een neptablet zegt "ken je niet", en daarna "ok". */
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
        // ook als je zelf opnieuw koppelt met de neptablet: "ok" zonder bewijs telt niet
        p.got.clear(); be.dextv.remote.PhoneForTest two = ph; two.open("127.0.0.1", fake.getLocalPort()); until("afgebroken", "mislukt"); assertFalse(p.got.toString().contains("verbonden")); assertEquals(before, ph.saved());
        fake.close(); p.got.clear(); ph.at("127.0.0.1", port); until("echte tablet werkt nog", "can open");
    }

    /** 2: iemand ertussen geeft alles door en wil meeliften. */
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

    /** 3: raden, met verbreken na elke poging. Hoogstens drie pogingen voor er een pauze komt, die telkens langer wordt. */
    @Test public void guessing() throws Exception {
        Remote.listener = new Runnable() { public void run() { } }; // het slechtste geval: de instellingen staan open, dus geen grens op het aantal pincodes
        int tries = 0; long[] pauses = {30000, 60000, 300000, 300000};
        for (int round = 0; round < 4; round++) {
            int here = 0;
            for (int i = 0; i < 12; i++) {
                Socket x = socket(); Link l = Link.connect(x, String.format("%032x", tries * 100 + i + 1), null); l.write("hi gast"); String a = next(l);
                if (a.equals("wait") || a.equals("menu")) { x.close(); break; }
                assertEquals("pin", a); Pair g = new Pair(true, "12345x", l); l.write("pake " + g.message()); a = next(l); assertTrue(a, a.startsWith("pake ")); here++; tries++;
                if (i % 2 == 0) { x.close(); t.run(200); Thread.sleep(100); t.run(200); continue; } // verbreken zonder bewijs
                g.theirs(a.substring(5)); l.write("proof " + g.proof(true)); a = next(l); assertTrue(a, a.startsWith("no ") || a.equals("wait")); x.close(); t.run(200); Thread.sleep(100); t.run(200);
            }
            assertTrue("pogingen in ronde " + round + ": " + here, here <= 3); t.run((int) pauses[round] - 5000);
            Socket x = socket(); Link l = Link.connect(x, ME, null); l.write("hi gast"); assertEquals("nog in pauze, ronde " + round, "wait", next(l)); x.close(); t.run(6000); Thread.sleep(50);
        }
        assertTrue("" + tries, tries <= 12);
        pair(); Remote.listener = null; // de echte gsm kan nadien
    }

    /** 4: vreemden nemen geen plaatsen in, en berichten voor het koppelen worden niet opgespaard. */
    @Test public void flood() throws Exception {
        pair(); List<Socket> open = new ArrayList<Socket>(); int alive = 0; for (int i = 0; i < 20; i++) open.add(socket()); Thread.sleep(400);
        for (Socket x : open) { x.setSoTimeout(60); try { if (x.getInputStream().read() >= 0) fail(); } catch (SocketTimeoutException e) { alive++; } catch (SocketException e) { } } assertTrue("" + alive, alive <= 2);
        for (Socket x : open) x.close(); Thread.sleep(200); t.run(100);
        final TvTest.Phone q = p; q.got.clear(); ph.send("b back"); final ShadowAccessibilityService sh = Shadows.shadowOf(s); TvTest.wait("gekoppelde gsm werkt", new TvTest.Ok() { public boolean yes() { return sh.getGlobalActionsPerformed().size() == 1; } });
        for (String bad : new String[] {"b home", "pin 123456", "update", "set picture 1 1", "pake kort", "proof " + Link.hex(new byte[32])}) { Link l = Link.connect(socket(), ME, null); l.write("hi gast"); assertEquals("pin", next(l)); l.write(bad); assertEquals(bad, "dicht", next(l)); t.run(100); Remote.resetPauseForTest(); }
        assertEquals(1, sh.getGlobalActionsPerformed().size()); assertFalse(st.remoteMirror());
        // na vijf pincodes zonder succes verschijnt er geen meer, tenzij de instellingen openstaan
        int shown = 0; for (int i = 0; i < 9; i++) { Socket x = socket(); Link l = Link.connect(x, ME, null); l.write("hi gast"); if (next(l).equals("pin")) shown++; x.close(); t.run(100); Thread.sleep(80); t.run(100); } assertEquals(5, shown);
    }

    /** Doet zich voor als een app van voor 1.4. Verscheen de uitleg op de tv? */
    boolean old() throws Exception {
        Socket x = socket(); java.io.DataOutputStream o = new java.io.DataOutputStream(x.getOutputStream()); o.writeInt(0x44585431); o.writeByte(0); o.write(new byte[32]); o.writeShort(91); o.write(new byte[91]); assertEquals(2, x.getInputStream().read()); x.close();
        for (int i = 0; i < 8 && s.oldForTest() == null; i++) { Thread.sleep(50); t.run(50); } return s.oldForTest() != null;
    }

    /** De oude manier van koppelen wordt geweigerd, en een oudere tablet brengt de gsm niet terug naar de oude manier. */
    @Test public void oldWay() throws Exception {
        Socket x = socket(); java.io.DataOutputStream o = new java.io.DataOutputStream(x.getOutputStream()); o.writeInt(0x44585431); o.writeByte(0); o.write(new byte[32]); o.writeShort(91); o.write(new byte[91]); assertEquals(2, x.getInputStream().read()); assertEquals(-1, x.getInputStream().read()); x.close(); assertNull(s.pinForTest());
        TvTest.wait("uitleg op de tv", new TvTest.Ok() { public boolean yes() { return s.oldForTest() != null; } }); android.view.View v = s.oldForTest(); assertTrue(((android.widget.TextView) ((android.widget.LinearLayout) v).getChildAt(2)).getText().toString().contains("versie 1.7"));
        android.view.ViewGroup.LayoutParams lp = v.getLayoutParams(); v.measure(android.view.View.MeasureSpec.makeMeasureSpec(lp.width, 1 << 30), android.view.View.MeasureSpec.makeMeasureSpec(lp.height, 1 << 30)); v.layout(0, 0, lp.width, lp.height); android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(lp.width, lp.height, android.graphics.Bitmap.Config.ARGB_8888); v.draw(new android.graphics.Canvas(bm));
        try (java.io.FileOutputStream f = new java.io.FileOutputStream("/tmp/shots/m2-oud.png")) { bm.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, f); }
        t.run(21000); assertNull(s.oldForTest());
        // blijven storen lukt niet: hoogstens drie keer per uur, ook na uit- en aanzetten; met de instellingen open wel
        int seen = 1; for (int i = 0; i < 8; i++) { if (old()) seen++; t.run(21000); assertNull(s.oldForTest()); } assertEquals(3, seen);
        Remote.listener = new Runnable() { @Override public void run() { } }; assertTrue(old()); t.run(21000); Remote.listener = null; assertFalse(old());
        t.run(3600000); assertTrue(old()); t.run(21000); assertNull(s.oldForTest());
        final ServerSocket later = new ServerSocket(0); new Thread() { @Override public void run() { try { Socket y = later.accept(); y.getOutputStream().write(2); y.getOutputStream().flush(); Thread.sleep(300); y.close(); } catch (Exception e) { } } }.start();
        ph.open("127.0.0.1", later.getLocalPort()); until("gsm te oud", "mislukt"); assertTrue(p.got.toString(), p.got.toString().contains("nieuwere versie van DeX TV Remote")); later.close(); p.got.clear();
        final ServerSocket old = new ServerSocket(0); final int[] calls = {0}, mode = {-1};
        new Thread() { @Override public void run() { try { while (true) { Socket y = old.accept(); calls[0]++; java.io.DataInputStream d = new java.io.DataInputStream(y.getInputStream()); d.readInt(); mode[0] = d.readUnsignedByte(); d.readFully(new byte[32]); d.readFully(new byte[d.readUnsignedShort()]); y.close(); } } catch (java.io.IOException e) { } } }.start();
        ph.open("127.0.0.1", old.getLocalPort()); until("te oud", "mislukt"); Thread.sleep(600); t.run(600); assertEquals(1, calls[0]); assertEquals(2, mode[0]); assertTrue(p.got.toString(), p.got.toString().contains("DeX TV 1.23")); old.close();
    }

    /** Pair op zich: foute pincode, gewijzigde berichten en teruggekaatste berichten, aan beide kanten. */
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

    /** 5: gekoppelde gsm's van een oudere versie blijven gekoppeld, maar staan niet meer bij wat in de back-up gaat. */
    @Test public void moved() throws Exception {
        android.content.SharedPreferences o = t.ctx.getSharedPreferences("tv", 0), n = t.ctx.getSharedPreferences("geheim", 0); n.edit().clear().commit();
        o.edit().putString("phones", ME + " " + Link.hex(new byte[32]) + " Mijn gsm").putString("tabletId", "abcd").putBoolean("fastPaired", true).putBoolean("powerDirect", true).putBoolean("remote", true).commit();
        Store x = new Store(t.ctx); assertEquals("Mijn gsm", x.phones().get(0)[2]); assertEquals("abcd", x.tabletId()); assertTrue(x.fastPaired()); assertTrue(x.powerDirect()); assertTrue(x.remote());
        for (String k : new String[] {"phones", "tabletId", "fastPaired", "powerDirect", "adbLeft"}) assertFalse(k, o.contains(k)); assertEquals("abcd", new Store(t.ctx).tabletId());
    }
}
