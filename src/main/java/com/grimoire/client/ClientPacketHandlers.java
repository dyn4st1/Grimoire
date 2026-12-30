package com.grimoire.client;

import com.grimoire.client.gui.DungeonResultScreen;
import com.grimoire.client.gui.GrimoireBookScreen;
import com.grimoire.client.render.SeveranceWorldRenderer;
import com.grimoire.client.render.SpellEffectsRenderer;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.HunterPackets;
import net.minecraft.client.Minecraft;

/**
 * Client-only packet handler target invoked via DistExecutor from CastingPackets & HunterPackets (v0.4.1).
 */
public final class ClientPacketHandlers {
    private ClientPacketHandlers() {}

    public static void handleInstantCast(CastingPackets.S2CInstantCastPacket packet) {
        ClientCastingManager.onInstantCastAck(packet);
    }

    public static void handleCastStateSync(CastingPackets.S2CCastStateSyncPacket packet) {
        ClientCastingManager.onServerStateSync(packet);
    }

    public static void handleSpellEffect(CastingPackets.S2CSpellEffectPacket packet) {
        SpellEffectsRenderer.spawnFromPacket(packet);
    }

    public static void handleSeveranceVisual(CastingPackets.S2CSeveranceVisualPacket packet) {
        SeveranceWorldRenderer.spawnSlash(packet);
    }

    public static void handleSeveranceProgress(CastingPackets.S2CSeveranceProgressPacket packet) {
        SeveranceWorldRenderer.updateSlashProgress(packet);
    }

    public static void handleHunterProfileSync(HunterProfile profile) {
        ClientHunterData.updateProfile(profile);
        GrimoireBookScreen.refreshIfOpen();
    }

    public static void handlePlayerEquipmentVisual(HunterPackets.S2CPlayerEquipmentVisualPacket packet) {
        ClientEquipmentCache.update(packet);
    }

    public static void handleDungeonResult(HunterPackets.S2CDungeonResultPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new DungeonResultScreen(packet));
    }
}
