package com.ferluht.fm1sampler;

/** JNI bindings of native-lib.cpp (Session + SamplerApp + SamplerUI + Oboe). */
public final class Native {
    static { System.loadLibrary("fm1sampler"); }
    public static native long create(String dataDir, String sampleDir);
    public static native void destroy(long h);
    public static native int startAudio(long h, int deviceId);
    public static native int startInput(long h, int deviceId);
    public static native void stopAudio(long h);
    public static native boolean audioDead(long h);
    public static native int xruns(long h);
    public static native void midiIn(long h, byte[] data, int off, int n);
    /** A note from another keyboard (Xkey, FM-1 over Bluetooth): plays the selected track with its velocity. */
    public static native void extNote(long h, int note, int velocity, boolean down, int source);   // source 0 USB keyboard, 1 FM-1 over Bluetooth
    public static native void linkResync(long h);
    /** source 1 = the FM-1 over Bluetooth: a note on arrived on this channel (0..15). */
    public static native void extSeen(long h, int source, int channel);
    /** The channel (0..15) the Xkey's pass-through goes out on. */
    public static native int xkeyChannel(long h);
    /** MIDI for the Bluetooth FM-1, taken once: {delayUs, len, b0, b1, b2} per message. */
    public static native int[] linkOut(long h);
    public static native byte[] tick(long h, long nowMs);
    public static native boolean wantFile(long h);
    public static native void importFile(long h, String path);
    public static native void say(long h, String message);
    public static native void uiLink(long h, boolean midi, boolean usbAudio);
    public static native Object[] uiFrame(long h, float w, float hh, float top, float bottom, long nowMs);
    public static native void uiTouch(long h, int action, float x, float y, long nowMs);
    private Native() { }
}
