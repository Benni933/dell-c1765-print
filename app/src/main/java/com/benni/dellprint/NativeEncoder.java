package com.benni.dellprint;

public final class NativeEncoder {
    static {
        System.loadLibrary("hbpl_encoder");
    }

    private NativeEncoder() {
    }

    public static native byte[] encodePage(int[] argbPixels, int width, int height, boolean color,
            boolean landscape, int pageIndex);
}
