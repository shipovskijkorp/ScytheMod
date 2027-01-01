package com.shipovskijkorp.scythes.mod.client;

import com.shipovskijkorp.scythes.mod.ScytheMod;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class WitheringAuraHudRenderer {
    public static void register() {
//? if >=26.4.1 {
        HudElementRegistry.addLast(ScytheMod.id("withering_aura_hud"), context -> {
//? } else {
        HudElementRegistry.addLast(ScytheMod.id("withering_aura_hud"), (context, tickCounter) -> {
//? }
            if (!WitheringAuraHudState.isActive() || !HeldScytheHudUtil.isHoldingWitheringScythe()) return;
            Minecraft client = Minecraft.getInstance();
            if (client.player == null) return;
            Component text = Component.translatable("hud.scythes.withering_aura", WitheringAuraHudState.getSecondsLeft());
            int sw = client.getWindow().getGuiScaledWidth();
            int sh = client.getWindow().getGuiScaledHeight();
            int w = client.font.width(text);
            context.text(client.font, text, (sw - w) / 2, sh / 2 + 30, 0xFF8E44AD);
        });
    }
}
