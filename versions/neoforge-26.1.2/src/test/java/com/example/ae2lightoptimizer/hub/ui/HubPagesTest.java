package com.example.ae2lightoptimizer.hub.ui;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class HubPagesTest {
    @Test void everyPhysicalMemberHasExactlyOnePageRow(){
        for(int count : new int[]{0,1,9,10,11,20,29,31,216,1331}) {
            int pages=HubPages.count(count), observed=0;
            for(int i=0;i<pages;i++) for(int row=0;row<HubPages.SIZE && i*HubPages.SIZE+row<count;row++) observed++;
            assertEquals(count,observed);
            assertEquals(0,HubPages.clamp(Integer.MIN_VALUE,pages));
            assertEquals(pages-1,HubPages.clamp(Integer.MAX_VALUE,pages));
        }
        assertEquals(134,HubPages.count(1331));
        assertEquals(3,HubPages.count(29));
        for(int physicalRows=1;physicalRows<=HubPages.SIZE;physicalRows++) {
            for(int count=0;count<=1331;count++) {
                int pages=HubPages.count(count,physicalRows);
                assertTrue(pages>=1 && (long)pages*physicalRows>=count);
                assertTrue(count==0 || (long)(pages-1)*physicalRows<count);
            }
        }
    }
    @Test void stalePageAndNonexistentRowTicketsAreRejected(){
        int g=HubPages.MAX_REVISION;
        for(int i=0;i<HubPages.SIZE;i++){
            int t=HubPages.ticket(g,i);
            assertEquals(i,HubPages.row(t,g));
            assertEquals(-1,HubPages.row(t,HubPages.advance(g)));
        }
        assertEquals(-1,HubPages.row(-1,g));
        for (int invalid = HubPages.SIZE; invalid < 16; invalid++) {
            assertEquals(-1,HubPages.row(HubPages.ticket(g,invalid),g));
        }
        assertEquals(1,HubPages.advance(g));
    }
}
