// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import dimattie123.vistryx.link.Link;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.DatagramSocket;
import java.nio.channels.FileChannel;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

/**
 * The remote has fixed ports, so only one test on this computer can use it at a time. A test that starts the remote calls
 * take() first and waits there for its turn. If Java crashes, the system gives the turn back by itself.
 */
final class PortLock {
    private static FileChannel turn;

    private PortLock() {}

    static void take() {
        if (turn != null) return;
        try {
            turn = FileChannel.open(Paths.get(System.getProperty("java.io.tmpdir"), "vistryx-test-ports.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            turn.lock();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** After every test, once the remote has stopped. */
    static void free() throws InterruptedException {
        if (turn == null) return;
        try {
            // A remote that is still running would take the messages of the next test, so that is a mistake in this test. Closing can take a moment.
            for (long end = System.nanoTime() + 2000000000L; !unused(); Thread.sleep(20))
                if (System.nanoTime() > end) throw new AssertionError("This test did not stop its remote");
        } finally {
            try { turn.close(); } catch (IOException e) { /* then it was closed already */ }
            turn = null;
        }
    }

    private static boolean unused() {
        try (DatagramSocket s = new DatagramSocket(Link.FIND_PORT)) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
