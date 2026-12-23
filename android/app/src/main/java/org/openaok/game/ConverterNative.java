package org.openaok.game;

public final class ConverterNative {
    static { System.loadLibrary("converter"); }
    public static native int dump(String input, String output, String version);
    public static native int quantize(String input, String palette, String output);
    static volatile boolean cancelled;
    static volatile ConvertActivity owner;
    public static void check(String stage, int percent) {
        if (cancelled) throw new IllegalStateException("Conversion cancelled");
        ConvertActivity a = owner;
        if (a != null) a.progress(stage, percent);
    }
    private ConverterNative() {}
}
