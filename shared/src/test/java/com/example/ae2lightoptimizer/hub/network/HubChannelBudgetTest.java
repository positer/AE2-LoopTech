package com.example.ae2lightoptimizer.hub.network;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class HubChannelBudgetTest {
    @Test void aggregateBeforeScalingAndNeverWrap() {
        assertEquals(192,HubChannelBudget.capacity(192,1,false));
        assertEquals(640,HubChannelBudget.capacity(192+128,2,false));
        assertEquals(Integer.MAX_VALUE,HubChannelBudget.capacity(1331L*Integer.MAX_VALUE,4,false));
        assertEquals(Integer.MAX_VALUE,HubChannelBudget.capacity(192,1,true));
        assertEquals(0,HubChannelBudget.capacity(0,1,false));
        assertEquals(Integer.MAX_VALUE,HubChannelBudget.capacity(0,1,true));
    }
    @Test void oneReservedRequestAcrossSixOutputsRegardlessOfTraversalOrder() {
        for(int when:new int[]{0,90,191,192,1000}) {
            int outside=0,used=0;boolean hub=false;
            for(int i=0;i<1200;i++){
                boolean demand=i==when;
                if(HubChannelBudget.canAssign(192,used,hub,demand)){
                    if(demand)hub=true;else outside++;
                    used++;
                }
            }
            assertTrue(hub);assertEquals(191,outside);assertEquals(192,used);
        }
    }
    @Test void emptyPoolAndSingletonReservation() {
        assertFalse(HubChannelBudget.canAssign(0,0,false,true));
        assertFalse(HubChannelBudget.canAssign(1,0,false,false));
        assertTrue(HubChannelBudget.canAssign(1,0,false,true));
        assertFalse(HubChannelBudget.canAssign(1,1,true,false));
    }
}