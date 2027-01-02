package com.shipovskijkorp.scythes.mod.util;
public interface ShadowFlags {
    int STEP = 1, AURA = 2, LIGHT_AURA = 4;
    int scythes$shadowFlags();
    void scythes$setShadowFlags(int flags);
    default boolean scythes$shadowStep() { return (scythes$shadowFlags() & STEP) != 0; }
    default boolean scythes$lightAura() { return (scythes$shadowFlags() & LIGHT_AURA) != 0; }
    default boolean scythes$shadowAura() { return (scythes$shadowFlags() & AURA) != 0; }
}
