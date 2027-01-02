package com.shipovskijkorp.scythes.mod.client;

import java.util.Set;

/** A per-client light-engine overlay. Nothing is placed or stored in the world. */
public interface GuardianLightSources {
    int LIGHT_LEVEL = 12;
    void scythes$updateGuardianLights(Set<Long> positions, boolean refresh);
}
