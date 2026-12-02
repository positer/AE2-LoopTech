package com.example.ae2lightoptimizer.hub.network;

/** AE2's counters are signed ints; additive sources are accumulated before scaling in longs. */
public final class HubChannelBudget {
    private HubChannelBudget(){}
    public static int capacity(long base,int multiplier,boolean infinite){
        if(infinite)return Integer.MAX_VALUE;
        if(base<=0)return 0;
        int m=Math.max(1,multiplier);
        return base>Integer.MAX_VALUE/m?Integer.MAX_VALUE:(int)(base*m);
    }
    public static boolean canAssign(int capacity,int consumed,boolean demandAssigned,boolean demand){
        return consumed < capacity && (demand || demandAssigned || consumed < capacity-1);
    }
}