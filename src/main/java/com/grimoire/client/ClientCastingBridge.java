package com.grimoire.client;

import com.grimoire.spell.SeveranceAngle;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * Dedicated-server-safe bridge from common Item hooks to client-only ClientCastingManager.
 */
public final class ClientCastingBridge {
    private ClientCastingBridge() {}

    public static void onLocalUseStart(InteractionHand hand, SeveranceAngle angle) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientCastingManager.onLocalUseStart(hand, angle));
    }

    public static void onLocalUseRelease(Player player) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientCastingManager.onLocalUseRelease(player));
    }
}
