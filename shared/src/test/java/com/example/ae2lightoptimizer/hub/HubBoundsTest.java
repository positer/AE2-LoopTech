package com.example.ae2lightoptimizer.hub;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class HubBoundsTest {
    @Test void everyPermittedSizeHasExactlyMatchingEmptySolidAndShellCounts() {
        for(int n=3;n<=13;n++) {
            assertTrue(HubBounds.accepts(n));int[] counts=new int[4];
            for(int x=0;x<n;x++) for(int y=0;y<n;y++) for(int z=0;z<n;z++)
                counts[HubBounds.planes(x,y,z,n-1)]++;
            assertArrayEquals(new int[]{(n-2)*(n-2)*(n-2),6*(n-2)*(n-2),12*(n-2),8},counts);
        }
    }
    @Test void illegalSizesIncludeBothImmediateNeighborsOfAllowedInterval() {
        for(int n:new int[]{-1,0,1,2,14,15,Integer.MIN_VALUE,Integer.MAX_VALUE})assertFalse(HubBounds.accepts(n));
    }
}
