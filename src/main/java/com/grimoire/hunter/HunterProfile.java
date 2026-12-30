package com.grimoire.hunter;

import com.grimoire.GrimoireMod;
import com.grimoire.api.HunterSpecialty;
import com.grimoire.equipment.MagicEquipmentData;
import com.grimoire.quest.QuestId;
import com.grimoire.spell.SpellMasteryData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Serializable, persistent Hunter profile for Age of Fallen Realms (v0.5.0).
 *
 * Safe save-upgrade guarantee from v0.4.1 -> v0.5.0:
 * - Preserves Hunter rank, unlocked spells, dungeon clear/failure counts, first-clear claim set,
 *   promotion trial flag, D-rank promotion flag, completed quests, pending overflow rewards, and return point.
 * - Safely migrates v0.4.1's 6-slot RadialSlots into v0.5.0's 4-slot mouse casting bar:
 *   keeps slots 0..3 intact, and guarantees any spell previously sitting in slot 4 or 5 stays unlocked in unlockedSpells.
 * - Initializes independent 4-slot MagicEquipmentData (AppearanceMode.MAGIC) and SpellMasteryData cleanly.
 */
public final class HunterProfile {
    public static final int DATA_VERSION = 2;
    public static final int CAST_SLOT_COUNT = 4;
    /** Alias retained for clean call-site readability across UI & wheel. */
    public static final int RADIAL_SLOT_COUNT = CAST_SLOT_COUNT;
    public static final int REQUIRED_DISTINCT_E_DUNGEONS = 3;

    public static final ResourceLocation WIND_GUST_ID = GrimoireMod.id("wind_gust");
    public static final ResourceLocation RIFT_SLASH_ID = GrimoireMod.id("rift_slash");
    public static final ResourceLocation FLASH_STEP_ID = GrimoireMod.id("flash_step");
    public static final ResourceLocation VITAL_BREATH_ID = GrimoireMod.id("vital_breath");
    public static final ResourceLocation STONE_AEGIS_ID = GrimoireMod.id("stone_aegis");
    public static final ResourceLocation FROST_RING_ID = GrimoireMod.id("frost_ring");
    public static final ResourceLocation EMBER_SIGIL_ID = GrimoireMod.id("ember_sigil");
    public static final ResourceLocation THUNDER_LANCE_ID = GrimoireMod.id("thunder_lance");
    public static final ResourceLocation RIFT_FAULT_ID = GrimoireMod.id("rift_fault");
    public static final ResourceLocation GRAVITY_ANCHOR_ID = GrimoireMod.id("gravity_anchor");
    public static final ResourceLocation CRYSTAL_BASTION_ID = GrimoireMod.id("crystal_bastion");
    public static final ResourceLocation WORLD_SEVERANCE_ID = GrimoireMod.id("world_severance");

    public static final Set<ResourceLocation> CANONICAL_E_DUNGEON_IDS = Set.of(
            GrimoireMod.id("withered_forest"),
            GrimoireMod.id("silent_mine"),
            GrimoireMod.id("permafrost_wastes"),
            GrimoireMod.id("amber_ruins"),
            GrimoireMod.id("shattered_sky")
    );

    public record PendingItemReward(ResourceLocation itemId, int count) {}

    private int dataVersion = DATA_VERSION;
    private boolean initialized = false;
    private HunterRank rank = HunterRank.E;
    private HunterSpecialty specialty = HunterSpecialty.NONE;
    private final Set<ResourceLocation> unlockedSpells = new LinkedHashSet<>();
    private final ResourceLocation[] castSlots = new ResourceLocation[CAST_SLOT_COUNT];
    private int selectedSlot = 0;
    private final EnumSet<QuestId> completedQuests = EnumSet.noneOf(QuestId.class);
    private final Map<ResourceLocation, Integer> dungeonClears = new LinkedHashMap<>();
    private final Map<ResourceLocation, Integer> dungeonFailures = new LinkedHashMap<>();
    private final Set<ResourceLocation> claimedFirstClearDungeons = new LinkedHashSet<>();
    private final List<PendingItemReward> pendingRewards = new ArrayList<>();
    private boolean promotionTrialDCompleted = false;
    private boolean firstPromotionClaimed = false;

    // v0.5.0 independent magic equipment & per-spell mastery systems
    private MagicEquipmentData equipment = new MagicEquipmentData();
    private SpellMasteryData mastery = new SpellMasteryData();

    // Saved return anchor prior to entering a dungeon dimension
    private boolean hasReturnPoint = false;
    private ResourceLocation returnDimension = ResourceLocation.tryParse("minecraft:overworld");
    private double returnX = 0.0;
    private double returnY = 80.0;
    private double returnZ = 0.0;
    private float returnYaw = 0.0F;
    private float returnPitch = 0.0F;

    // Transient runtime info synced for client HUD
    @Nullable
    private ResourceLocation activeDungeonId = null;
    private int activeDungeonStageOrdinal = 0;
    private boolean activeDungeonIsTrial = false;
    private float activeShieldHp = 0.0F;
    private float activeShieldMaxHp = 0.0F;
    private int phaseShiftRemainingTicks = 0;
    private int amplificationRemainingTicks = 0;

    public HunterProfile() {}

    public void initializeNewHunter() {
        if (this.initialized) {
            ensureMinimumDefaults();
            return;
        }
        this.dataVersion = DATA_VERSION;
        this.initialized = true;
        this.rank = HunterRank.E;
        this.specialty = HunterSpecialty.NONE;
        this.unlockedSpells.clear();
        this.unlockedSpells.add(WIND_GUST_ID);
        this.unlockedSpells.add(RIFT_SLASH_ID);
        for (int i = 0; i < CAST_SLOT_COUNT; i++) {
            this.castSlots[i] = null;
        }
        this.castSlots[0] = WIND_GUST_ID;
        this.castSlots[1] = RIFT_SLASH_ID;
        this.selectedSlot = 0;
        this.completedQuests.add(QuestId.OBTAIN_GRIMOIRE);
        this.equipment = new MagicEquipmentData();
        this.mastery = new SpellMasteryData();
    }

    public void ensureMinimumDefaults() {
        this.initialized = true;
        this.dataVersion = DATA_VERSION;
        this.unlockedSpells.add(WIND_GUST_ID);
        this.unlockedSpells.add(RIFT_SLASH_ID);
        this.completedQuests.add(QuestId.OBTAIN_GRIMOIRE);
        if (completedQuests.contains(QuestId.CAST_WIND_GUST) && completedQuests.contains(QuestId.CAST_RIFT_SLASH)) {
            this.unlockedSpells.add(FLASH_STEP_ID);
        }
        if (this.equipment == null) this.equipment = new MagicEquipmentData();
        if (this.mastery == null) this.mastery = new SpellMasteryData();

        boolean anySlotSet = false;
        for (ResourceLocation slot : castSlots) {
            if (slot != null) {
                anySlotSet = true;
                break;
            }
        }
        if (!anySlotSet) {
            castSlots[0] = WIND_GUST_ID;
            castSlots[1] = RIFT_SLASH_ID;
            selectedSlot = 0;
        }
        selectedSlot = Math.max(0, Math.min(CAST_SLOT_COUNT - 1, selectedSlot));
    }

    public int getDataVersion() { return dataVersion; }
    public boolean isInitialized() { return initialized; }
    public HunterRank getRank() { return rank; }
    public void setRank(HunterRank rank) { this.rank = rank != null ? rank : HunterRank.E; }
    public HunterSpecialty getSpecialty() { return specialty; }
    public void setSpecialty(HunterSpecialty specialty) { this.specialty = specialty != null ? specialty : HunterSpecialty.NONE; }

    public MagicEquipmentData getEquipment() { return equipment; }
    public SpellMasteryData getMastery() { return mastery; }

    public Set<ResourceLocation> getUnlockedSpells() { return Collections.unmodifiableSet(unlockedSpells); }
    public boolean isSpellUnlocked(ResourceLocation spellId) { return spellId != null && unlockedSpells.contains(spellId); }
    public boolean unlockSpell(ResourceLocation spellId) { return spellId != null && unlockedSpells.add(spellId); }

    public boolean canCastSpell(ResourceLocation spellId, boolean isCreative) {
        if (spellId == null) return false;
        return isCreative || unlockedSpells.contains(spellId);
    }

    /** Places a newly unlocked spell into the first empty 4-slot cast bar slot if not already slotted. */
    public int autoSlotIfFree(ResourceLocation spellId) {
        if (spellId == null) return -1;
        for (ResourceLocation s : castSlots) {
            if (spellId.equals(s)) return -1;
        }
        for (int i = 0; i < CAST_SLOT_COUNT; i++) {
            if (castSlots[i] == null) {
                castSlots[i] = spellId;
                return i;
            }
        }
        return -1;
    }

    @Nullable
    public ResourceLocation getCastSlot(int index) {
        if (index < 0 || index >= CAST_SLOT_COUNT) return null;
        return castSlots[index];
    }

    /** Alias retained for clean migration across existing callers. */
    @Nullable
    public ResourceLocation getRadialSlot(int index) {
        return getCastSlot(index);
    }

    public ResourceLocation[] getRadialSlotsCopy() {
        ResourceLocation[] copy = new ResourceLocation[CAST_SLOT_COUNT];
        System.arraycopy(castSlots, 0, copy, 0, CAST_SLOT_COUNT);
        return copy;
    }

    public boolean setCastSlot(int index, @Nullable ResourceLocation spellId, boolean isCreative) {
        if (index < 0 || index >= CAST_SLOT_COUNT) return false;
        if (spellId != null && !canCastSpell(spellId, isCreative)) {
            return false;
        }
        castSlots[index] = spellId;
        return true;
    }

    public boolean setRadialSlot(int index, @Nullable ResourceLocation spellId, boolean isCreative) {
        return setCastSlot(index, spellId, isCreative);
    }

    public int getSelectedSlot() { return selectedSlot; }

    public boolean setSelectedSlot(int index) {
        if (index < 0 || index >= CAST_SLOT_COUNT) return false;
        this.selectedSlot = index;
        return true;
    }

    @Nullable
    public ResourceLocation getSelectedSpellId() { return castSlots[selectedSlot]; }

    public Set<QuestId> getCompletedQuests() { return Collections.unmodifiableSet(completedQuests); }
    public boolean isQuestCompleted(QuestId quest) { return quest != null && completedQuests.contains(quest); }
    public boolean completeQuest(QuestId quest) { return quest != null && completedQuests.add(quest); }

    public Map<ResourceLocation, Integer> getDungeonClears() { return Collections.unmodifiableMap(dungeonClears); }
    public Map<ResourceLocation, Integer> getDungeonFailures() { return Collections.unmodifiableMap(dungeonFailures); }
    public int getClearCount(ResourceLocation dungeonId) { return dungeonClears.getOrDefault(dungeonId, 0); }
    public int getFailureCount(ResourceLocation dungeonId) { return dungeonFailures.getOrDefault(dungeonId, 0); }

    public int getTotalClears() {
        int total = 0;
        for (int v : dungeonClears.values()) total += v;
        return total;
    }

    public int getTotalFailures() {
        int total = 0;
        for (int v : dungeonFailures.values()) total += v;
        return total;
    }

    public int getDistinctClearedEDungeonCount() {
        int distinct = 0;
        for (ResourceLocation id : CANONICAL_E_DUNGEON_IDS) {
            if (dungeonClears.getOrDefault(id, 0) > 0) {
                distinct++;
            }
        }
        return distinct;
    }

    public void recordDungeonClear(ResourceLocation dungeonId) {
        if (dungeonId == null) return;
        dungeonClears.put(dungeonId, dungeonClears.getOrDefault(dungeonId, 0) + 1);
        if (getDistinctClearedEDungeonCount() >= REQUIRED_DISTINCT_E_DUNGEONS) {
            completedQuests.add(QuestId.CLEAR_THREE_E_DUNGEONS);
        }
    }

    public void recordDungeonFailure(ResourceLocation dungeonId) {
        if (dungeonId == null) return;
        dungeonFailures.put(dungeonId, dungeonFailures.getOrDefault(dungeonId, 0) + 1);
    }

    public boolean hasClaimedFirstClear(ResourceLocation dungeonId) {
        return dungeonId != null && claimedFirstClearDungeons.contains(dungeonId);
    }

    public boolean tryClaimFirstClear(ResourceLocation dungeonId) {
        return dungeonId != null && claimedFirstClearDungeons.add(dungeonId);
    }

    public Set<ResourceLocation> getClaimedFirstClearDungeons() {
        return Collections.unmodifiableSet(claimedFirstClearDungeons);
    }

    public List<PendingItemReward> getPendingRewards() {
        return Collections.unmodifiableList(pendingRewards);
    }

    public int getPendingRewardTotalStacks() {
        return pendingRewards.size();
    }

    public void addPendingReward(ResourceLocation itemId, int count) {
        if (itemId == null || count <= 0) return;
        for (int i = 0; i < pendingRewards.size(); i++) {
            PendingItemReward existing = pendingRewards.get(i);
            if (existing.itemId().equals(itemId)) {
                pendingRewards.set(i, new PendingItemReward(itemId, existing.count() + count));
                return;
            }
        }
        pendingRewards.add(new PendingItemReward(itemId, count));
    }

    public void setPendingRewards(List<PendingItemReward> updated) {
        pendingRewards.clear();
        if (updated != null) {
            for (PendingItemReward r : updated) {
                if (r != null && r.itemId() != null && r.count() > 0) {
                    pendingRewards.add(r);
                }
            }
        }
    }

    // ---- E -> D Promotion Rules ----

    public boolean isPromotionTrialDUnlocked() {
        return PromotionRule.E_TO_D.isTrialUnlocked(this);
    }

    public boolean isPromotionTrialDCompleted() {
        return promotionTrialDCompleted;
    }

    public void markPromotionTrialDCompleted() {
        this.promotionTrialDCompleted = true;
        this.completedQuests.add(QuestId.COMPLETE_PROMOTION_TRIAL);
    }

    public boolean isFirstPromotionClaimed() {
        return firstPromotionClaimed;
    }

    public boolean canPromoteToD() {
        return PromotionRule.E_TO_D.isPromotionReady(this);
    }

    public boolean tryPromoteToD() {
        if (!canPromoteToD()) {
            return false;
        }
        this.rank = HunterRank.D;
        this.firstPromotionClaimed = true;
        this.completedQuests.add(QuestId.CLEAR_AND_PROMOTE_D);
        return true;
    }

    // ---- Return point persistence ----

    public boolean hasReturnPoint() { return hasReturnPoint && returnDimension != null; }
    public ResourceLocation getReturnDimension() { return returnDimension; }
    public double getReturnX() { return returnX; }
    public double getReturnY() { return returnY; }
    public double getReturnZ() { return returnZ; }
    public float getReturnYaw() { return returnYaw; }
    public float getReturnPitch() { return returnPitch; }

    public void setReturnPoint(ResourceLocation dimId, double x, double y, double z, float yaw, float pitch) {
        this.hasReturnPoint = dimId != null;
        this.returnDimension = dimId;
        this.returnX = x;
        this.returnY = y;
        this.returnZ = z;
        this.returnYaw = yaw;
        this.returnPitch = pitch;
    }

    public void clearReturnPoint() { this.hasReturnPoint = false; }

    @Nullable public ResourceLocation getActiveDungeonId() { return activeDungeonId; }
    public int getActiveDungeonStageOrdinal() { return activeDungeonStageOrdinal; }
    public boolean isActiveDungeonTrial() { return activeDungeonIsTrial; }
    public float getActiveShieldHp() { return activeShieldHp; }
    public float getActiveShieldMaxHp() { return activeShieldMaxHp; }
    public int getPhaseShiftRemainingTicks() { return phaseShiftRemainingTicks; }
    public int getAmplificationRemainingTicks() { return amplificationRemainingTicks; }

    public void setActiveDungeonState(@Nullable ResourceLocation dungeonId, int stageOrdinal, boolean isTrial) {
        this.activeDungeonId = dungeonId;
        this.activeDungeonStageOrdinal = stageOrdinal;
        this.activeDungeonIsTrial = isTrial;
    }

    public void setActiveShield(float hp, float maxHp) {
        this.activeShieldHp = Math.max(0.0F, hp);
        this.activeShieldMaxHp = Math.max(0.0F, maxHp);
    }

    public void setRuntimeBuffTicks(int phaseShiftTicks, int ampTicks) {
        this.phaseShiftRemainingTicks = Math.max(0, phaseShiftTicks);
        this.amplificationRemainingTicks = Math.max(0, ampTicks);
    }

    // ---- NBT Serialization (backwards-compatible with v0.4.0 & v0.4.1 saves!) ----

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("DataVersion", DATA_VERSION);
        tag.putBoolean("Initialized", initialized);
        tag.putString("Rank", rank.getCode());
        tag.putString("Specialty", specialty.getId());
        tag.putInt("SelectedSlot", selectedSlot);
        tag.putBoolean("PromotionTrialDCompleted", promotionTrialDCompleted);
        tag.putBoolean("FirstPromotionClaimed", firstPromotionClaimed);

        ListTag spellsTag = new ListTag();
        for (ResourceLocation id : unlockedSpells) spellsTag.add(StringTag.valueOf(id.toString()));
        tag.put("UnlockedSpells", spellsTag);

        ListTag slotsTag = new ListTag();
        for (int i = 0; i < CAST_SLOT_COUNT; i++) {
            slotsTag.add(StringTag.valueOf(castSlots[i] != null ? castSlots[i].toString() : ""));
        }
        tag.put("RadialSlots", slotsTag);

        ListTag questsTag = new ListTag();
        for (QuestId q : completedQuests) questsTag.add(StringTag.valueOf(q.getId()));
        tag.put("CompletedQuests", questsTag);

        CompoundTag clearsTag = new CompoundTag();
        for (var e : dungeonClears.entrySet()) clearsTag.putInt(e.getKey().toString(), e.getValue());
        tag.put("DungeonClears", clearsTag);

        CompoundTag failsTag = new CompoundTag();
        for (var e : dungeonFailures.entrySet()) failsTag.putInt(e.getKey().toString(), e.getValue());
        tag.put("DungeonFailures", failsTag);

        ListTag claimedTag = new ListTag();
        for (ResourceLocation id : claimedFirstClearDungeons) claimedTag.add(StringTag.valueOf(id.toString()));
        tag.put("ClaimedFirstClears", claimedTag);

        ListTag pendingTag = new ListTag();
        for (PendingItemReward r : pendingRewards) {
            CompoundTag rt = new CompoundTag();
            rt.putString("Item", r.itemId().toString());
            rt.putInt("Count", r.count());
            pendingTag.add(rt);
        }
        tag.put("PendingRewards", pendingTag);

        tag.put("MagicEquipment", equipment.toNbt());
        tag.put("SpellMastery", mastery.toNbt());

        tag.putBoolean("HasReturnPoint", hasReturnPoint);
        if (hasReturnPoint && returnDimension != null) {
            tag.putString("ReturnDimension", returnDimension.toString());
            tag.putDouble("ReturnX", returnX);
            tag.putDouble("ReturnY", returnY);
            tag.putDouble("ReturnZ", returnZ);
            tag.putFloat("ReturnYaw", returnYaw);
            tag.putFloat("ReturnPitch", returnPitch);
        }
        return tag;
    }

    public static HunterProfile fromNbt(CompoundTag tag) {
        HunterProfile p = new HunterProfile();
        if (tag == null || tag.isEmpty()) return p;

        int savedVer = tag.getInt("DataVersion");
        p.dataVersion = DATA_VERSION;
        p.initialized = tag.getBoolean("Initialized");
        p.rank = HunterRank.byCode(tag.getString("Rank"));
        p.specialty = HunterSpecialty.byId(tag.getString("Specialty"));
        p.promotionTrialDCompleted = tag.getBoolean("PromotionTrialDCompleted");
        p.firstPromotionClaimed = tag.getBoolean("FirstPromotionClaimed");

        ListTag spellsTag = tag.getList("UnlockedSpells", Tag.TAG_STRING);
        for (int i = 0; i < spellsTag.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(spellsTag.getString(i));
            if (id != null) p.unlockedSpells.add(id);
        }

        // Safe v0.4.1 (6-slot) -> v0.5.0 (4-slot) migration!
        ListTag slotsTag = tag.getList("RadialSlots", Tag.TAG_STRING);
        for (int i = 0; i < slotsTag.size(); i++) {
            String raw = slotsTag.getString(i);
            ResourceLocation id = raw.isEmpty() ? null : ResourceLocation.tryParse(raw);
            if (i < CAST_SLOT_COUNT) {
                p.castSlots[i] = id;
            } else if (id != null && !WORLD_SEVERANCE_ID.equals(id)) {
                // Any non-forbidden spell sitting in old slots 4..5 is guaranteed to remain unlocked!
                p.unlockedSpells.add(id);
            }
        }
        p.selectedSlot = Math.max(0, Math.min(CAST_SLOT_COUNT - 1, tag.getInt("SelectedSlot")));

        ListTag questsTag = tag.getList("CompletedQuests", Tag.TAG_STRING);
        for (int i = 0; i < questsTag.size(); i++) {
            QuestId q = QuestId.byId(questsTag.getString(i));
            if (q != null) p.completedQuests.add(q);
        }

        CompoundTag clearsTag = tag.getCompound("DungeonClears");
        for (String key : clearsTag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) p.dungeonClears.put(id, clearsTag.getInt(key));
        }

        CompoundTag failsTag = tag.getCompound("DungeonFailures");
        for (String key : failsTag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) p.dungeonFailures.put(id, failsTag.getInt(key));
        }

        ListTag claimedTag = tag.getList("ClaimedFirstClears", Tag.TAG_STRING);
        for (int i = 0; i < claimedTag.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(claimedTag.getString(i));
            if (id != null) p.claimedFirstClearDungeons.add(id);
        }

        ListTag pendingTag = tag.getList("PendingRewards", Tag.TAG_COMPOUND);
        for (int i = 0; i < pendingTag.size(); i++) {
            CompoundTag rt = pendingTag.getCompound(i);
            ResourceLocation itemId = ResourceLocation.tryParse(rt.getString("Item"));
            int count = rt.getInt("Count");
            if (itemId != null && count > 0) {
                p.pendingRewards.add(new PendingItemReward(itemId, count));
            }
        }

        // Load v0.5.0 equipment & mastery (or initialize cleanly for legacy v0.4.1 saves)
        p.equipment = tag.contains("MagicEquipment", Tag.TAG_COMPOUND)
                ? MagicEquipmentData.fromNbt(tag.getCompound("MagicEquipment"))
                : new MagicEquipmentData();
        p.mastery = tag.contains("SpellMastery", Tag.TAG_COMPOUND)
                ? SpellMasteryData.fromNbt(tag.getCompound("SpellMastery"))
                : new SpellMasteryData();

        p.hasReturnPoint = tag.getBoolean("HasReturnPoint");
        if (p.hasReturnPoint) {
            p.returnDimension = ResourceLocation.tryParse(tag.getString("ReturnDimension"));
            p.returnX = tag.getDouble("ReturnX");
            p.returnY = tag.getDouble("ReturnY");
            p.returnZ = tag.getDouble("ReturnZ");
            p.returnYaw = tag.getFloat("ReturnYaw");
            p.returnPitch = tag.getFloat("ReturnPitch");
            if (p.returnDimension == null) p.hasReturnPoint = false;
        }

        if (savedVer < DATA_VERSION && p.initialized) {
            p.ensureMinimumDefaults();
        }
        return p;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeNbt(toNbt());
        equipment.encode(buf);
        mastery.encode(buf);
        buf.writeBoolean(activeDungeonId != null);
        if (activeDungeonId != null) {
            buf.writeResourceLocation(activeDungeonId);
            buf.writeVarInt(activeDungeonStageOrdinal);
            buf.writeBoolean(activeDungeonIsTrial);
        }
        buf.writeFloat(activeShieldHp);
        buf.writeFloat(activeShieldMaxHp);
        buf.writeVarInt(phaseShiftRemainingTicks);
        buf.writeVarInt(amplificationRemainingTicks);
    }

    public static HunterProfile decode(FriendlyByteBuf buf) {
        CompoundTag nbt = buf.readNbt();
        HunterProfile profile = fromNbt(nbt);
        profile.equipment = MagicEquipmentData.decode(buf);
        profile.mastery = SpellMasteryData.decode(buf);
        if (buf.readBoolean()) {
            profile.activeDungeonId = buf.readResourceLocation();
            profile.activeDungeonStageOrdinal = buf.readVarInt();
            profile.activeDungeonIsTrial = buf.readBoolean();
        }
        profile.activeShieldHp = buf.readFloat();
        profile.activeShieldMaxHp = buf.readFloat();
        profile.phaseShiftRemainingTicks = buf.readVarInt();
        profile.amplificationRemainingTicks = buf.readVarInt();
        return profile;
    }
}
