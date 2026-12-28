package com.example.ae2lightoptimizer.hub;

/** Geometry is the only shared code here: neither generation exports Minecraft ABI types. */
public final class HubBounds {
    public static final int MIN = 3, MAX = 13;
    public static boolean accepts(int n) {
        return com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBounds().accepts(n);
    }
    public static boolean accepts(int x, int y, int z) {
        return accepts(x) && accepts(y) && accepts(z);
    }

    /** Number of boundary planes meeting at the point (0 inside, 1 face, 2/3 frame). */
    public static int planes(int x, int y, int z, int lastX, int lastY, int lastZ) {
        return (x==0||x==lastX?1:0)+(y==0||y==lastY?1:0)+(z==0||z==lastZ?1:0);
    }

    public static int planes(int x, int y, int z, int last) {
        return planes(x, y, z, last, last, last);
    }
    private HubBounds(){}
}
