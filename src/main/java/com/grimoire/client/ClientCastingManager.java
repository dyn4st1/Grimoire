package com.grimoire.client;

import com.grimoire.casting.CastingState;
import com.grimoire.casting.SpellTimeline;
import com.grimoire.client.audio.AudioDuckingManager;
import com.grimoire.client.audio.SpellAudioManager;
import com.grimoire.client.gui.GrimoireBookScreen;
import com.grimoire.client.gui.SkillWheelScreen;
import com.grimoire.client.render.SeverancePostProcessor;
import com.grimoire.client.render.SeveranceWorldRenderer;
import com.grimoire.client.render.SpellEffectsRenderer;
import com.grimoire.config.ClientConfig;
import com.grimoire.config.ServerConfig;
import com.grimoire.GrimoireMod;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.HunterPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModSounds;
import com.grimoire.spell.CastType;
import com.grimoire.spell.InstantBehavior;
import com.grimoire.spell.RiftSlashSpell;
import com.grimoire.spell.SeveranceAngle;
import com.grimoire.spell.Spell;
import com.grimoire.spell.SpellRegistry;
import com.grimoire.spell.WorldSeveranceSpell;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Continuous-time universal 4-slot mouse casting director with Normal/Casting dual modes (v0.5.0).
 *
 * Dual Player Operation Modes (toggled via G):
 * - NORMAL MODE: 100% untouched vanilla Minecraft attack, mine, place, and item-use controls.
 * - CASTING MODE: Intercepts vanilla mouse interactions cleanly and routes the 4 rebindable
 *   casting slots (default LMB / RMB / Side1 / Side2) to instant/chanted spells.
 *
 * Auto-Hiding HUD Support:
 * - Tracks `hudLastActivityNanos` so TomeHud stays visible for 4.0s on mode toggle, slot edit,
 *   cast start/release, or H peek, then smoothly fades out to a tiny mode badge (NEVER hides mid-chant!).
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientCastingManager {
    public static final float HUD_VISIBLE_SECONDS = 4.0F;
    public static final float HUD_FADE_SECONDS = 0.55F;

    private static final SpellAudioManager AUDIO = new SpellAudioManager();

    private static boolean castingMode = false;
    private static long hudLastActivityNanos = 0L;

    private static int activeCastId = 0;
    private static ResourceLocation activeSpellId = WorldSeveranceSpell.ID;
    private static int activeChantTicks = 70;
    private static CastingState localPhase = CastingState.IDLE;
    private static InteractionHand activeHand = InteractionHand.MAIN_HAND;

    private static int activeHoldSlotIndex = -1;
    private static InputConstants.Key lockedHoldKey = null;

    private static SeveranceAngle selectedAngle = SeveranceAngle.DEFAULT;
    private static SeveranceAngle lockedReleaseAngle = SeveranceAngle.DEFAULT;

    private static long phaseStartNanos = 0L;
    private static long continuousClockOriginNanos = System.nanoTime();
    private static SpellTimeline.Snapshot currentSnapshot = SpellTimeline.Snapshot.NEUTRAL;
    private static SpellTimeline.Snapshot cancelStartSnapshot = SpellTimeline.Snapshot.NEUTRAL;

    private static long instantGestureStartNanos = 0L;
    private static ResourceLocation instantGestureSpellId = null;
    private static long basicChantReleaseStartNanos = 0L;
    private static ResourceLocation basicChantReleaseSpellId = null;

    private static boolean equipped, keyHeld, acknowledgedReady;
    private static long pauseStarted;

    private ClientCastingManager() {}

    public static void setEquipped(boolean value) { equipped = value; }

    public static boolean isCastingMode() { return castingMode; }

    public static boolean isCasting() {
        return localPhase.isActivelyChanting() || localPhase.isPostReleasePresentation();
    }

    public static void triggerHudDisplay() {
        hudLastActivityNanos = System.nanoTime();
    }

    /** Returns 0.0 (collapsed to tiny mode badge) .. 1.0 (full bottom-left HUD visible). */
    public static float getHudVisibilityAlpha() {
        if (localPhase.isActivelyChanting() || localPhase.isPostReleasePresentation()) {
            return 1.0F; // NEVER auto-hide during chanting or release!
        }
        if (hudLastActivityNanos == 0L) return 0.0F;
        float elapsed = (float) ((System.nanoTime() - hudLastActivityNanos) * 1.0e-9);
        if (elapsed <= HUD_VISIBLE_SECONDS) return 1.0F;
        float fade = 1.0F - (elapsed - HUD_VISIBLE_SECONDS) / HUD_FADE_SECONDS;
        return Math.max(0.0F, Math.min(1.0F, fade));
    }

    public static void toggleCastingMode() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (!available(p)) return;
        castingMode = !castingMode;
        triggerHudDisplay();

        if (!castingMode && localPhase.isActivelyChanting()) {
            keyHeld = false;
            lockedHoldKey = null;
            activeHoldSlotIndex = -1;
            beginCancelRecovery(WorldSeveranceSpell.ID.equals(activeSpellId));
            NetworkHandler.CHANNEL.sendToServer(new CastingPackets.C2SCancelCastingPacket(activeCastId));
        }

        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(
                    ModSounds.PAGE_TURN.get(), castingMode ? 1.25F : 0.88F, 0.45F
            ));
        }
        p.displayClientMessage(
                Component.translatable(castingMode ? "grimoire.mode.entered_casting" : "grimoire.mode.entered_normal")
                        .withStyle(castingMode ? ChatFormatting.AQUA : ChatFormatting.GRAY),
                true
        );
    }

    public static boolean available(LocalPlayer p) {
        return p != null && !p.isSpectator() && (equipped || p.isCreative() || ClientHunterData.getProfile().isInitialized());
    }

    public static boolean ready() { return acknowledgedReady && localPhase.isActivelyChanting(); }
    public static float elapsed() { return (float) ((System.nanoTime() - phaseStartNanos) * 1.0e-9); }

    public static float progress() {
        float denom = Math.max(1.0F, activeChantTicks);
        return Math.min(1.0F, elapsed() * 20.0F / denom);
    }

    public static ResourceLocation getActiveSpellId() { return activeSpellId; }
    public static int getActiveChantTicks() { return activeChantTicks; }
    public static int getActiveHoldSlotIndex() { return activeHoldSlotIndex; }
    public static SpellTimeline.Snapshot getCurrentSnapshot() { return currentSnapshot; }
    public static CastingState getLocalPhase() { return localPhase; }
    public static InteractionHand getActiveHand() { return activeHand; }
    public static SeveranceAngle getSelectedAngle() { return selectedAngle; }

    public static boolean isWorldSeveranceActive() {
        return WorldSeveranceSpell.ID.equals(activeSpellId) && localPhase != CastingState.IDLE;
    }

    public static boolean isCastingBasicChant() {
        return !WorldSeveranceSpell.ID.equals(activeSpellId) && localPhase.isActivelyChanting();
    }

    public static boolean isCastingRiftSlash() {
        return RiftSlashSpell.ID.equals(activeSpellId) && localPhase.isActivelyChanting();
    }

    public static float getInstantGestureElapsed() {
        if (instantGestureStartNanos == 0L) return 99.0F;
        return (float) ((System.nanoTime() - instantGestureStartNanos) * 1.0e-9);
    }

    public static ResourceLocation getInstantGestureSpellId() { return instantGestureSpellId; }

    public static float getBasicReleaseElapsed() {
        if (basicChantReleaseStartNanos == 0L) return 99.0F;
        return (float) ((System.nanoTime() - basicChantReleaseStartNanos) * 1.0e-9);
    }

    public static ResourceLocation getBasicReleaseSpellId() { return basicChantReleaseSpellId; }

    public static SeveranceAngle getActiveVisualAngle() {
        if (localPhase.isPostReleasePresentation() || getBasicReleaseElapsed() < 0.45F) {
            return lockedReleaseAngle;
        }
        return selectedAngle;
    }

    public static float getContinuousTimeSeconds() {
        return (float) ((System.nanoTime() - continuousClockOriginNanos) * 1.0e-9);
    }

    public static void cycleSelectedAngle() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!available(player)) return;
        selectedAngle = selectedAngle.next();
        triggerHudDisplay();
        player.displayClientMessage(
                Component.translatable("grimoire.actionbar.angle_changed", selectedAngle.getDisplayName()),
                true
        );
        NetworkHandler.CHANNEL.sendToServer(new CastingPackets.C2SSetAnglePacket(selectedAngle.getId()));
    }

    /** Legacy item right-click bridge (used if player right-clicks AncientGrimoireItem directly in Normal mode). */
    public static void onLocalUseStart(InteractionHand hand, SeveranceAngle stackAngle) {
        Spell selected = ClientHunterData.getSelectedSpell();
        if (selected != null) {
            onLocalSpellCastStart(hand, ClientHunterData.getProfile().getSelectedSlot(), selected, stackAngle, null);
        }
    }

    public static void onLocalSpellCastStart(
            InteractionHand hand,
            int slotIndex,
            Spell spell,
            SeveranceAngle stackAngle,
            KeyMapping triggerMapping
    ) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || spell == null) return;

        triggerHudDisplay();

        if (!ClientHunterData.getProfile().canCastSpell(spell.getId(), player.isCreative())) {
            player.displayClientMessage(Component.translatable("grimoire.actionbar.spell_locked",
                    Component.translatable(spell.getTranslationKey())), true);
            return;
        }

        if (!player.isCreative() && ClientHunterData.isOnCooldown(spell.getId())) {
            float rem = ClientHunterData.getCooldownRemainingSeconds(spell.getId());
            player.displayClientMessage(Component.translatable("grimoire.actionbar.spell_cooldown",
                    Component.translatable(spell.getTranslationKey()),
                    String.format("%.1f", rem)), true);
            return;
        }

        if (stackAngle != null) {
            selectedAngle = stackAngle;
        }

        if (spell.getCastType() == CastType.INSTANT) {
            InstantBehavior behavior = spell.getDefinition().instantBehavior();
            if (localPhase.isActivelyChanting()) {
                if (behavior == InstantBehavior.BLOCK_DURING_CHANT) {
                    return;
                }
                if (behavior == InstantBehavior.INTERRUPT_CHANT) {
                    keyHeld = false;
                    lockedHoldKey = null;
                    activeHoldSlotIndex = -1;
                    beginCancelRecovery(WorldSeveranceSpell.ID.equals(activeSpellId));
                }
                // ALLOW_DURING_CHANT (Stone Aegis / Crystal Bastion) leaves active chant completely intact!
            }
            if (!localPhase.isActivelyChanting() || behavior == InstantBehavior.INTERRUPT_CHANT) {
                instantGestureSpellId = spell.getId();
                instantGestureStartNanos = System.nanoTime();
            }
            NetworkHandler.CHANNEL.sendToServer(
                    new CastingPackets.C2SStartCastingPacket(hand == InteractionHand.MAIN_HAND, slotIndex, spell.getId(), selectedAngle.getId())
            );
            return;
        }

        if (spell.getCastType() != CastType.CHANTED || localPhase.isActivelyChanting()) {
            return;
        }

        activeHand = hand;
        activeSpellId = spell.getId();
        activeChantTicks = spell.getChantDurationTicks();
        activeHoldSlotIndex = slotIndex;
        lockedHoldKey = triggerMapping != null ? triggerMapping.getKey() : null;
        keyHeld = true;
        localPhase = CastingState.OPENING_BOOK;
        phaseStartNanos = System.nanoTime();
        activeCastId = 0;
        acknowledgedReady = false;

        if (WorldSeveranceSpell.ID.equals(activeSpellId)) {
            AUDIO.onChantStart();
        } else if (mc.getSoundManager() != null) {
            float pitch = RiftSlashSpell.ID.equals(activeSpellId) ? 1.0F : 1.14F;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.RIFT_CHARGE.get(), pitch, 0.58F));
        }

        NetworkHandler.CHANNEL.sendToServer(
                new CastingPackets.C2SStartCastingPacket(hand == InteractionHand.MAIN_HAND, slotIndex, spell.getId(), selectedAngle.getId())
        );
    }

    public static void onLocalUseRelease(Player player) {
        if (!localPhase.isActivelyChanting()) {
            return;
        }
        triggerHudDisplay();
        float chantDurationSec = Math.max(0.25F, activeChantTicks / 20.0F);
        float elapsedSec = (float) ((System.nanoTime() - phaseStartNanos) * 1.0e-9);

        if (acknowledgedReady || elapsedSec >= chantDurationSec - 0.04F) {
            lockedReleaseAngle = selectedAngle;
            int viewChunks = Minecraft.getInstance().options.getEffectiveRenderDistance();
            NetworkHandler.CHANNEL.sendToServer(new CastingPackets.C2SReleaseCastingPacket(
                    activeCastId,
                    player.getYRot(),
                    player.getXRot(),
                    lockedReleaseAngle.getId(),
                    viewChunks
            ));
        } else {
            beginCancelRecovery(WorldSeveranceSpell.ID.equals(activeSpellId));
            NetworkHandler.CHANNEL.sendToServer(new CastingPackets.C2SCancelCastingPacket(activeCastId));
        }
    }

    public static void onInstantCastAck(CastingPackets.S2CInstantCastPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        triggerHudDisplay();
        if (packet.cooldownTicks() > 0 && mc.player != null && !mc.player.isCreative()) {
            ClientHunterData.setSpellCooldown(packet.spellId(), packet.cooldownTicks());
        }
        if (packet.castId() > 0 && !localPhase.isActivelyChanting()) {
            instantGestureSpellId = packet.spellId();
            instantGestureStartNanos = System.nanoTime();
            com.grimoire.client.audio.SpellVoiceManager.playForSpell(packet.spellId());
        }
    }

    public static void onServerStateSync(CastingPackets.S2CCastStateSyncPacket packet) {
        CastingState serverState = CastingState.fromOrdinal(packet.stateOrdinal());
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation spellId = packet.spellId();

        if (packet.cooldownTicks() > 0 && mc.player != null && !mc.player.isCreative()) {
            ClientHunterData.setSpellCooldown(spellId, packet.cooldownTicks());
            if (WorldSeveranceSpell.ID.equals(spellId)) {
                mc.player.getCooldowns().addCooldown(
                        com.grimoire.registry.ModItems.ANCIENT_GRIMOIRE.get(),
                        packet.cooldownTicks()
                );
            }
        }

        if (packet.castId() > 0 && serverState.isActivelyChanting()) {
            if (!keyHeld || localPhase == CastingState.CANCELLED) return;
            acknowledgedReady = (serverState == CastingState.READY);
            activeCastId = packet.castId();
            activeSpellId = spellId;
            if (packet.chantDurationTicks() > 0) {
                activeChantTicks = packet.chantDurationTicks();
            }
        }

        if (serverState == CastingState.RELEASING) {
            keyHeld = false;
            lockedHoldKey = null;
            activeHoldSlotIndex = -1;
            triggerHudDisplay();
            if (!WorldSeveranceSpell.ID.equals(spellId)) {
                lockedReleaseAngle = SeveranceAngle.byId(packet.angleId());
                basicChantReleaseSpellId = spellId;
                basicChantReleaseStartNanos = System.nanoTime();
                localPhase = CastingState.IDLE;
                currentSnapshot = SpellTimeline.Snapshot.NEUTRAL;
                return;
            }
            activeSpellId = WorldSeveranceSpell.ID;
            lockedReleaseAngle = SeveranceAngle.byId(packet.angleId());
            localPhase = CastingState.RELEASING;
            phaseStartNanos = System.nanoTime();
            AUDIO.onReleaseStart();
        } else if (serverState == CastingState.CANCELLED) {
            keyHeld = false;
            lockedHoldKey = null;
            activeHoldSlotIndex = -1;
            if (localPhase.isActivelyChanting()) {
                beginCancelRecovery(WorldSeveranceSpell.ID.equals(activeSpellId));
            }
        } else if (serverState == CastingState.IDLE) {
            if (localPhase.isActivelyChanting()) {
                keyHeld = false;
                lockedHoldKey = null;
                activeHoldSlotIndex = -1;
                beginCancelRecovery(false);
            }
        } else if (serverState.isActivelyChanting()) {
            activeSpellId = spellId;
            if (packet.chantDurationTicks() > 0) {
                activeChantTicks = packet.chantDurationTicks();
            }
            selectedAngle = SeveranceAngle.byId(packet.angleId());
            if (!localPhase.isActivelyChanting()) {
                localPhase = serverState;
                phaseStartNanos = System.nanoTime();
                if (WorldSeveranceSpell.ID.equals(activeSpellId)) {
                    AUDIO.onChantStart();
                } else {
                    com.grimoire.client.audio.SpellVoiceManager.playForSpell(activeSpellId);
                }
            } else {
                localPhase = serverState;
            }
        }
    }

    private static void beginCancelRecovery(boolean playCloseSound) {
        com.grimoire.client.audio.SpellVoiceManager.stopCurrent();
        if (!WorldSeveranceSpell.ID.equals(activeSpellId)) {
            localPhase = CastingState.IDLE;
            currentSnapshot = SpellTimeline.Snapshot.NEUTRAL;
            return;
        }
        cancelStartSnapshot = currentSnapshot;
        localPhase = CastingState.CANCELLED;
        phaseStartNanos = System.nanoTime();
        AUDIO.onCancel(playCloseSound);
    }

    public static void forceResetAll() {
        keyHeld = acknowledgedReady = false;
        lockedHoldKey = null;
        activeHoldSlotIndex = -1;
        pauseStarted = 0;
        activeCastId = 0;
        localPhase = CastingState.IDLE;
        currentSnapshot = SpellTimeline.Snapshot.NEUTRAL;
        cancelStartSnapshot = SpellTimeline.Snapshot.NEUTRAL;
        instantGestureStartNanos = 0L;
        basicChantReleaseStartNanos = 0L;
        AUDIO.resetAll();
        com.grimoire.client.audio.SpellVoiceManager.stopCurrent();
        AudioDuckingManager.restoreImmediately();
        SeveranceWorldRenderer.clearAll();
        SpellEffectsRenderer.clearAll();
    }

    public static void onResourceReload() {
        if (localPhase.isActivelyChanting()) {
            NetworkHandler.CHANNEL.sendToServer(new CastingPackets.C2SCancelCastingPacket(activeCastId));
        }
        forceResetAll();
    }

    public static void updatePerFrame() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null || mc.level == null) {
            if (localPhase != CastingState.IDLE || AudioDuckingManager.isDuckingActive()) {
                forceResetAll();
            }
            return;
        }

        if (mc.isPaused() && localPhase.isActivelyChanting()) {
            NetworkHandler.CHANNEL.sendToServer(new CastingPackets.C2SCancelCastingPacket(activeCastId));
            keyHeld = false;
            lockedHoldKey = null;
            activeHoldSlotIndex = -1;
            beginCancelRecovery(WorldSeveranceSpell.ID.equals(activeSpellId));
        }
        if (mc.isPaused()) {
            if (pauseStarted == 0) pauseStarted = System.nanoTime();
            AudioDuckingManager.restoreImmediately();
            return;
        }
        if (pauseStarted != 0) {
            phaseStartNanos += System.nanoTime() - pauseStarted;
            pauseStarted = 0;
        }

        if (localPhase.isActivelyChanting()) {
            if (!player.isAlive() || !available(player) || mc.screen != null || !mc.isWindowActive() || player.isUsingItem() || !castingMode) {
                keyHeld = false;
                lockedHoldKey = null;
                activeHoldSlotIndex = -1;
                beginCancelRecovery(WorldSeveranceSpell.ID.equals(activeSpellId));
                NetworkHandler.CHANNEL.sendToServer(new CastingPackets.C2SCancelCastingPacket(activeCastId));
            }
        }

        if (!WorldSeveranceSpell.ID.equals(activeSpellId) && localPhase.isActivelyChanting()) {
            currentSnapshot = SpellTimeline.Snapshot.NEUTRAL;
            if (AudioDuckingManager.isDuckingActive()) {
                AudioDuckingManager.restoreImmediately();
            }
            float durSec = Math.max(0.25F, activeChantTicks / 20.0F);
            if (elapsed() >= durSec) {
                localPhase = CastingState.READY;
            }
            return;
        }

        long now = System.nanoTime();
        float elapsedSec = (float) ((now - phaseStartNanos) * 1.0e-9);
        float continuousTime = getContinuousTimeSeconds();

        if (localPhase.isActivelyChanting()) {
            float chantDurationSec = Math.max(0.5F, ServerConfig.chantDurationTicks() / 20.0F);
            currentSnapshot = SpellTimeline.evaluateChanting(elapsedSec, chantDurationSec, continuousTime);
            localPhase = currentSnapshot.state();
            float canonicalSec = elapsedSec * (SpellTimeline.STAGE_5_END / chantDurationSec);
            AUDIO.updateChant(canonicalSec);
            AudioDuckingManager.setTargetGain(currentSnapshot.ambientAudioGain());
        } else if (localPhase.isPostReleasePresentation()) {
            currentSnapshot = SpellTimeline.evaluateRelease(elapsedSec, ClientConfig.flashIntensity());
            localPhase = currentSnapshot.state();
            AUDIO.updateRelease(elapsedSec);
            AudioDuckingManager.setTargetGain(currentSnapshot.ambientAudioGain());
            if (localPhase == CastingState.IDLE) {
                currentSnapshot = SpellTimeline.Snapshot.NEUTRAL;
                AudioDuckingManager.restoreImmediately();
            }
        } else if (localPhase == CastingState.CANCELLED) {
            currentSnapshot = SpellTimeline.evaluateCancelRecovery(cancelStartSnapshot, elapsedSec);
            AudioDuckingManager.setTargetGain(currentSnapshot.ambientAudioGain());
            if (elapsedSec >= SpellTimeline.CANCEL_RECOVERY_DURATION) {
                localPhase = CastingState.IDLE;
                currentSnapshot = SpellTimeline.Snapshot.NEUTRAL;
                AudioDuckingManager.restoreImmediately();
            }
        } else {
            currentSnapshot = SpellTimeline.Snapshot.NEUTRAL;
            if (AudioDuckingManager.isDuckingActive()) {
                AudioDuckingManager.restoreImmediately();
            }
        }
    }

    private static boolean isPhysicalKeyDown(Minecraft mc, InputConstants.Key key) {
        if (key == null || key.getValue() == InputConstants.UNKNOWN.getValue()) return false;
        long win = mc.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.KEYSYM) {
            return InputConstants.isKeyDown(win, key.getValue());
        }
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(win, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return false;
    }

    /**
     * In CASTING MODE, intercepts ALL vanilla attack/mine/place/use interactions so mouse clicks
     * NEVER trigger both a spell and a vanilla attack/block-break/item-use!
     * In NORMAL MODE, does nothing at all so vanilla controls remain 100% untouched.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onVanillaInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!castingMode) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !available(mc.player)) return;
        if (event.isAttack() || event.isUseItem() || event.isPickBlock()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** Routes raw mouse press/release for the 4 casting slots when in Casting Mode. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onMouseInput(InputEvent.MouseButton.Pre event) {
        if (!castingMode) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (mc.screen != null || !mc.isWindowActive() || !available(p) || !p.isAlive()) return;

        int button = event.getButton();
        int action = event.getAction();

        for (int i = 0; i < GrimoireKeybinds.CAST_SLOTS.length; i++) {
            KeyMapping km = GrimoireKeybinds.CAST_SLOTS[i];
            if (!km.matchesMouse(button)) continue;

            if (action == GLFW.GLFW_PRESS) {
                triggerCastSlot(p, i, km);
            } else if (action == GLFW.GLFW_RELEASE) {
                if (keyHeld && activeHoldSlotIndex == i) {
                    keyHeld = false;
                    lockedHoldKey = null;
                    activeHoldSlotIndex = -1;
                    onLocalUseRelease(p);
                }
            }
            // Cancel vanilla mouse propagation for bound casting mouse buttons in Casting Mode
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                event.setCanceled(true);
            }
            return;
        }
    }

    /** Routes keyboard-rebound casting slots (for players on laptops/mice without side buttons!). */
    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (!castingMode) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (mc.screen != null || !mc.isWindowActive() || !available(p) || !p.isAlive()) return;

        int keyCode = event.getKey();
        int scanCode = event.getScanCode();
        int action = event.getAction();

        for (int i = 0; i < GrimoireKeybinds.CAST_SLOTS.length; i++) {
            KeyMapping km = GrimoireKeybinds.CAST_SLOTS[i];
            if (km.getKey().getType() != InputConstants.Type.KEYSYM) continue;
            if (!km.matches(keyCode, scanCode)) continue;

            if (action == GLFW.GLFW_PRESS) {
                triggerCastSlot(p, i, km);
            } else if (action == GLFW.GLFW_RELEASE) {
                if (keyHeld && activeHoldSlotIndex == i) {
                    keyHeld = false;
                    lockedHoldKey = null;
                    activeHoldSlotIndex = -1;
                    onLocalUseRelease(p);
                }
            }
            return;
        }
    }

    private static void triggerCastSlot(LocalPlayer p, int slotIndex, KeyMapping km) {
        HunterProfile profile = ClientHunterData.getProfile();
        ResourceLocation spellId = profile.getCastSlot(slotIndex);
        if (spellId == null) {
            triggerHudDisplay();
            p.displayClientMessage(Component.translatable("grimoire.actionbar.slot_empty", slotIndex + 1), true);
            return;
        }
        Spell spell = SpellRegistry.get(spellId).orElse(null);
        if (spell != null) {
            onLocalSpellCastStart(InteractionHand.MAIN_HAND, slotIndex, spell, selectedAngle, km);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;

        SeveranceWorldRenderer.tickClient();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;

        // Drain unused KeyMapping click counters for CAST_SLOTS so vanilla doesn't buffer stale clicks
        for (KeyMapping km : GrimoireKeybinds.CAST_SLOTS) {
            while (km.consumeClick()) {}
        }

        while (GrimoireKeybinds.TOGGLE_CAST_MODE.consumeClick()) {
            if (mc.screen == null) {
                toggleCastingMode();
            }
        }

        while (GrimoireKeybinds.PEEK_HUD.consumeClick()) {
            if (mc.screen == null && available(p)) {
                triggerHudDisplay();
            }
        }

        while (GrimoireKeybinds.OPEN_EQUIPMENT.consumeClick()) {
            if (mc.screen == null && available(p)) {
                cancelIfChantingBeforeGui();
                NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SOpenMagicEquipmentPacket());
                return;
            }
        }

        while (GrimoireKeybinds.OPEN_GRIMOIRE.consumeClick()) {
            if (mc.screen == null && available(p)) {
                cancelIfChantingBeforeGui();
                if (mc.getSoundManager() != null) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.BOOK_OPEN.get(), 1.05F, 0.55F));
                }
                mc.setScreen(new GrimoireBookScreen());
                return;
            }
        }

        while (GrimoireKeybinds.SKILL_WHEEL.consumeClick()) {
            if (mc.screen == null && available(p) && !localPhase.isActivelyChanting()) {
                triggerHudDisplay();
                mc.setScreen(new SkillWheelScreen());
                return;
            }
        }

        while (GrimoireKeybinds.CYCLE_ANGLE.consumeClick()) {
            if (mc.screen == null) cycleSelectedAngle();
        }

        while (GrimoireKeybinds.OPEN_CONFIG.consumeClick()) {
            if (mc.screen == null && !localPhase.isActivelyChanting()) {
                mc.setScreen(new GrimoireConfigScreen(null));
                return;
            }
        }

        while (GrimoireKeybinds.RETRIEVE.consumeClick()) {
            if (mc.screen == null && equipped && !localPhase.isActivelyChanting()) {
                NetworkHandler.CHANNEL.sendToServer(new com.grimoire.casting.TomeSlot.Retrieve());
            }
        }

        // Safety fallback: if physical trigger key was released outside focus/window, release chant cleanly!
        if (keyHeld && lockedHoldKey != null) {
            if (mc.screen != null || !mc.isWindowActive() || !castingMode) {
                cancelIfChantingBeforeGui();
            } else if (!isPhysicalKeyDown(mc, lockedHoldKey)) {
                keyHeld = false;
                lockedHoldKey = null;
                activeHoldSlotIndex = -1;
                onLocalUseRelease(p);
            }
        }
    }

    private static void cancelIfChantingBeforeGui() {
        if (localPhase.isActivelyChanting()) {
            keyHeld = false;
            lockedHoldKey = null;
            activeHoldSlotIndex = -1;
            beginCancelRecovery(WorldSeveranceSpell.ID.equals(activeSpellId));
            NetworkHandler.CHANNEL.sendToServer(new CastingPackets.C2SCancelCastingPacket(activeCastId));
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            updatePerFrame();
        }
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && event.getEntity() == mc.player) {
            castingMode = false;
            forceResetAll();
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        equipped = false;
        castingMode = false;
        hudLastActivityNanos = 0L;
        selectedAngle = SeveranceAngle.DEFAULT;
        ClientHunterData.reset();
        ClientEquipmentCache.clear();
        forceResetAll();
        SeverancePostProcessor.releaseGpuResources();
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            forceResetAll();
        }
    }
}
