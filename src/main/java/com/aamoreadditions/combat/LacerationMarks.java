package com.aamoreadditions.combat;

import java.util.EnumMap;

/** State for one target. One shared, refreshing expiry per tool type. */
public final class LacerationMarks {
    private record Window(long started, long expires, int count) {}
    private final EnumMap<ToolCombatProfile,Window> windows=new EnumMap<>(ToolCombatProfile.class);
    public void expire(long now) {
        windows.values().removeIf(w -> now<w.started || now>=w.expires);
    }
    public int count(ToolCombatProfile tool,long now) {
        expire(now);
        var w=windows.get(tool); return w==null?0:w.count;
    }
    public boolean isEmpty() {return windows.isEmpty();}
    /** Returns true only on reaching the threshold; that tool's marks are consumed. */
    public boolean hit(ToolCombatProfile tool,long now) {
        expire(now);
        var w=windows.get(tool);
        int count=w==null?1:w.count+1;
        if(count>=tool.threshold) {windows.remove(tool); return true;}
        windows.put(tool,new Window(now,now+tool.markDuration,count));
        return false;
    }
}
