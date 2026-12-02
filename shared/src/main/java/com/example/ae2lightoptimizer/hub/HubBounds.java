package com.example.ae2lightoptimizer.hub;

/** Geometry is the only shared code here: neither generation exports Minecraft ABI types. */
public final class HubBounds {
    public static final int MIN = 3, MAX = 13;
    public static boolean accepts(int n) { return n >= MIN && n <= MAX; }
    /** Number of boundary planes meeting at the point (0 inside, 1 glass, 2/3 frame). */
    public static int planes(int x,int y,int z,int last) {
        return (x==0||x==last?1:0)+(y==0||y==last?1:0)+(z==0||z==last?1:0);
    }
    private HubBounds(){}
}
