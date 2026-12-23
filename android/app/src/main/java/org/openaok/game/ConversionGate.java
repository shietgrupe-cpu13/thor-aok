package org.openaok.game;

import java.util.concurrent.atomic.AtomicBoolean;

/** Only one conversion may own the staging directory in the converter process. */
final class ConversionGate {
    private static final AtomicBoolean active = new AtomicBoolean();
    static boolean acquire() { return active.compareAndSet(false, true); }
    static boolean running() { return active.get(); }
    static void release() { active.set(false); }
    private ConversionGate() {}
}
