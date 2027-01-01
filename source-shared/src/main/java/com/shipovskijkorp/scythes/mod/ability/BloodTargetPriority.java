package com.shipovskijkorp.scythes.mod.ability;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** Priority applies only after the caller has filtered out invalid combat targets. */
public final class BloodTargetPriority {
    private BloodTargetPriority() {}

    /** A harvest against players must not be completed by killing an easier mob. */
    public static <T> List<T> preferPlayers(List<T> targets, Predicate<T> isPlayer) {
        List<T> players = targets.stream().filter(isPlayer).toList();
        return players.isEmpty() ? targets : players;
    }

    /** Blender still hits all valid targets, but processes players first. */
    public static <T> List<T> playersFirst(List<T> targets, Predicate<T> isPlayer) {
        return targets.stream().sorted(Comparator.comparing(target -> !isPlayer.test(target))).toList();
    }
}
