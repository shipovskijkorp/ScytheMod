package com.shipovskijkorp.scythes.mod.ability;

/** Server-independent tuning and arithmetic for the shadow scythe. */
public final class ShadowRules {
    private ShadowRules() {}
    public static final int DARK_THRESHOLD = 8;
    public static final int STEP_HOLD_TICKS = 5, STEP_MAX_TICKS = 160, STEP_MAX_COOLDOWN_TICKS = 160;
    public static final int STEP_ENTRY_COST = 20, MOVE_TICKS_PER_DURABILITY = 5;
    public static final int STRIKE_COST = 20, STRIKE_COOLDOWN_TICKS = 160;
    public static final int STRIKE_EFFECT_TICKS = 60;
    public static final int AURA_COST = 100, AURA_TICKS = 400, AURA_COOLDOWN_TICKS = 600;
    public static final int MARKS_REQUIRED = 5, MARK_VULNERABILITY_TICKS = 80;
    public static final int SHADOW_FATAL_LIGHT = 9;
    public static final float SHADOW_HEALTH = 45, SHADOW_MELEE = 8, SHADOW_DARK_DAMAGE = 2;
    public static final double AURA_RADIUS = 10, STRIKE_RADIUS = 5;
    public static double speedBonus(int brightness) { return Math.max(0, 9 - Math.max(0, brightness)) * 0.06; }
    public static int effectiveBrightness(int brightness, boolean aura) { return Math.max(0, brightness - (aura ? 2 : 0)); }
    public static int deathLoss(int remaining) { return Math.max(0, remaining / 2); }
    public static int stepCooldown(int ticks) { return Math.max(0, Math.min(STEP_MAX_COOLDOWN_TICKS, ticks)); }
    /** The transformation doubles the current shadow-scythe walking speed. */
    public static double movementBonus(int brightness, boolean holdingScythe, boolean stepping) {
        double base = holdingScythe ? speedBonus(brightness) : 0;
        return stepping ? (1 + base) * 2 - 1 : base;
    }
    public static float elementalMultiplier(boolean light, boolean undead, boolean mob, boolean shadow) {
        if (shadow) return light ? 3f : 0.3f;
        return light ? (undead ? 2f : 1f) : (mob && !undead ? 2f : 1f);
    }
}
