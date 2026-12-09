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
    @Test void everyRectangularSizeHasTheCorrectInteriorFaceEdgeAndCornerCounts() {
        for (int width = 3; width <= 13; width++) {
            for (int height = 3; height <= 13; height++) {
                for (int length = 3; length <= 13; length++) {
                    assertTrue(HubBounds.accepts(width, height, length));
                    int[] cells = new int[4];
                    for (int x = 0; x < width; x++) for (int y = 0; y < height; y++) for (int z = 0; z < length; z++) {
                        cells[HubBounds.planes(x, y, z, width - 1, height - 1, length - 1)]++;
                    }
                    int x = width - 2, y = height - 2, z = length - 2;
                    assertArrayEquals(new int[]{x * y * z, 2 * (x * y + x * z + y * z), 4 * (x + y + z), 8}, cells);
                }
            }
        }
        assertFalse(HubBounds.accepts(2, 5, 13));
        assertFalse(HubBounds.accepts(3, 14, 13));
        assertFalse(HubBounds.accepts(3, 5, 14));
    }
}
