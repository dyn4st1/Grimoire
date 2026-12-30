package com.grimoire.client;

import com.grimoire.GrimoireMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Customizable client keybindings for Project Grimoire v0.5.0.
 *
 * Refactored 4-slot mouse casting & dual-mode layout:
 * - G: Toggle between Normal Mode (vanilla controls untouched) and Casting Mode
 * - B: Open Ancient Grimoire
 * - R: Open 4-Slot Quick Magic Wheel (replace/select the 4 casting slots)
 * - V: Cycle spatial slash cutting plane angle
 * - K: Open Magic Equipment screen directly
 * - H: Peek / show bottom-left magic HUD for 4 seconds
 * - Casting Slots 1..4 (active only in Casting Mode; 100% rebindable for devices without side buttons):
 *     Slot 1: Left Mouse Button (GLFW_MOUSE_BUTTON_LEFT)
 *     Slot 2: Right Mouse Button (GLFW_MOUSE_BUTTON_RIGHT)
 *     Slot 3: Mouse Side Button 1 (GLFW_MOUSE_BUTTON_4)
 *     Slot 4: Mouse Side Button 2 (GLFW_MOUSE_BUTTON_5)
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GrimoireKeybinds {
    public static final KeyMapping OPEN_GRIMOIRE = new KeyMapping(
            "key.grimoire.open_grimoire",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            "key.categories.grimoire"
    );

    public static final KeyMapping SKILL_WHEEL = new KeyMapping(
            "key.grimoire.skill_wheel",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            "key.categories.grimoire"
    );

    public static final KeyMapping TOGGLE_CAST_MODE = new KeyMapping(
            "key.grimoire.toggle_cast_mode",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            "key.categories.grimoire"
    );

    public static final KeyMapping CYCLE_ANGLE = new KeyMapping(
            "key.grimoire.cycle_angle",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            "key.categories.grimoire"
    );

    public static final KeyMapping OPEN_EQUIPMENT = new KeyMapping(
            "key.grimoire.open_equipment",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            "key.categories.grimoire"
    );

    public static final KeyMapping PEEK_HUD = new KeyMapping(
            "key.grimoire.peek_hud",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H,
            "key.categories.grimoire"
    );

    /** Four rebindable casting slot keys (default LMB, RMB, Mouse4, Mouse5 — active in Casting Mode). */
    public static final KeyMapping[] CAST_SLOTS = new KeyMapping[] {
            new KeyMapping("key.grimoire.cast_slot_1", KeyConflictContext.IN_GAME, InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_LEFT, "key.categories.grimoire"),
            new KeyMapping("key.grimoire.cast_slot_2", KeyConflictContext.IN_GAME, InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_RIGHT, "key.categories.grimoire"),
            new KeyMapping("key.grimoire.cast_slot_3", KeyConflictContext.IN_GAME, InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_4, "key.categories.grimoire"),
            new KeyMapping("key.grimoire.cast_slot_4", KeyConflictContext.IN_GAME, InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_5, "key.categories.grimoire")
    };

    public static final KeyMapping RETRIEVE = new KeyMapping(
            "key.grimoire.retrieve",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            "key.categories.grimoire"
    );

    public static final KeyMapping OPEN_CONFIG = new KeyMapping(
            "key.grimoire.open_config",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            "key.categories.grimoire"
    );

    private GrimoireKeybinds() {}

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_GRIMOIRE);
        event.register(SKILL_WHEEL);
        event.register(TOGGLE_CAST_MODE);
        event.register(CYCLE_ANGLE);
        event.register(OPEN_EQUIPMENT);
        event.register(PEEK_HUD);
        for (KeyMapping slotKey : CAST_SLOTS) {
            event.register(slotKey);
        }
        event.register(RETRIEVE);
        event.register(OPEN_CONFIG);
    }

    /** Short compact key label for HUD & 4-slot wheel badges (e.g., LMB, RMB, M4, M5, or custom key name). */
    public static String shortSlotKeyLabel(int slotIndex) {
        if (slotIndex < 0 || slotIndex >= CAST_SLOTS.length) return "?";
        InputConstants.Key key = CAST_SLOTS[slotIndex].getKey();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return switch (key.getValue()) {
                case GLFW.GLFW_MOUSE_BUTTON_LEFT -> "LMB";
                case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> "RMB";
                case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> "MMB";
                case GLFW.GLFW_MOUSE_BUTTON_4 -> "M4";
                case GLFW.GLFW_MOUSE_BUTTON_5 -> "M5";
                default -> "M" + (key.getValue() + 1);
            };
        }
        String raw = CAST_SLOTS[slotIndex].getTranslatedKeyMessage().getString();
        return raw.length() > 5 ? raw.substring(0, 5) : raw;
    }
}
