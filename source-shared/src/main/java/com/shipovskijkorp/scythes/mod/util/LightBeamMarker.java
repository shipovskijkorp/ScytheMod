package com.shipovskijkorp.scythes.mod.util;

/** Network marker for a transient display, never shown as a name tag. */
public interface LightBeamMarker {
    String NAME = "scythes:light_beam";
    boolean scythes$isLightBeam();
    void scythes$setLightBeam(boolean beam);
}
