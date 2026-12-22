package com.ourcreation.moltenventsplus.scanner;

import com.ourcreation.moltenventsplus.registry.VentRegistry;
import com.ourcreation.moltenventsplus.vent.OreStone;
import com.ourcreation.moltenventsplus.vent.OilVent;
import com.ourcreation.moltenventsplus.vent.VentTier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** One whitelisted material in one vent tier, including its active and dormant cores. */
public enum ScannerTarget {
    WATER_ASURINE(VentTier.WATER, OreStone.ASURINE),
    WATER_VERIDIUM(VentTier.WATER, OreStone.VERIDIUM),
    WATER_CRIMSITE(VentTier.WATER, OreStone.CRIMSITE),
    WATER_OCHRUM(VentTier.WATER, OreStone.OCHRUM),
    WATER_SCORCHIA(VentTier.WATER, OreStone.SCORCHIA),
    WATER_SCORIA(VentTier.WATER, OreStone.SCORIA),
    MOLTEN_ASURINE(VentTier.MOLTEN, OreStone.ASURINE),
    MOLTEN_VERIDIUM(VentTier.MOLTEN, OreStone.VERIDIUM),
    MOLTEN_CRIMSITE(VentTier.MOLTEN, OreStone.CRIMSITE),
    MOLTEN_OCHRUM(VentTier.MOLTEN, OreStone.OCHRUM),
    MOLTEN_SCORCHIA(VentTier.MOLTEN, OreStone.SCORCHIA),
    MOLTEN_SCORIA(VentTier.MOLTEN, OreStone.SCORIA),
    SUPERHEATED_ASURINE(VentTier.SUPERHEATED, OreStone.ASURINE),
    SUPERHEATED_VERIDIUM(VentTier.SUPERHEATED, OreStone.VERIDIUM),
    SUPERHEATED_CRIMSITE(VentTier.SUPERHEATED, OreStone.CRIMSITE),
    SUPERHEATED_OCHRUM(VentTier.SUPERHEATED, OreStone.OCHRUM),
    SUPERHEATED_SCORCHIA(VentTier.SUPERHEATED, OreStone.SCORCHIA),
    SUPERHEATED_SCORIA(VentTier.SUPERHEATED, OreStone.SCORIA),
    DESALTED_OIL(OilVent.DESALTED_OIL),
    PETROLEUM(OilVent.PETROLEUM);

    public enum Tier {
        WATER, MOLTEN, SUPERHEATED, OIL;

        public boolean available() { return this != OIL || OilVent.enabled(); }
    }

    private static final List<ScannerTarget> TARGETS = List.of(values());
    private static final Map<Tier, List<ScannerTarget>> BY_TIER = TARGETS.stream()
            .collect(Collectors.groupingBy(ScannerTarget::tier, Collectors.toUnmodifiableList()));
    private static final Map<String, ScannerTarget> BY_ID = TARGETS.stream()
            .collect(Collectors.toUnmodifiableMap(ScannerTarget::id, target -> target));
    private static final Map<ResourceLocation, ScannerTarget> BY_STRUCTURE = TARGETS.stream()
            .flatMap(target -> target.structures.stream().map(key -> Map.entry(key.location(), target)))
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    private final Tier tier;
    private final String id;
    private final ResourceLocation icon;
    private final List<ResourceKey<Structure>> structures;
    private final Set<ResourceLocation> cores;

    ScannerTarget(VentTier tier, OreStone stone) {
        this.tier = Tier.valueOf(tier.name());
        id = tier.id + "_" + stone.id;
        icon = VentRegistry.ventId(tier, stone, false);
        structures = tier == VentTier.MOLTEN
                ? List.of(structure("molten_vents:" + stone.id + "_vent"),
                          structure("molten_vents:aquatic_" + stone.id + "_vent"))
                : List.of(structure("create_water_vents:" + tier.id + "_" + stone.id + "_vent"));
        cores = Set.of(icon, VentRegistry.ventId(tier, stone, true));
    }

    ScannerTarget(OilVent oil) {
        tier = Tier.OIL;
        icon = oil.id();
        id = icon.getPath();
        structures = List.of(structure(icon.toString()));
        cores = Set.of(icon);
    }

    private static ResourceKey<Structure> structure(String id) {
        return ResourceKey.create(Registries.STRUCTURE, ResourceLocation.parse(id));
    }

    public String id() { return id; }
    public Tier tier() { return tier; }
    public int radius() { return 5_000; }
    public int maxResults() { return maxResults(tier); }
    public int warmupTicks() {
        return switch (tier) { case WATER -> 40; case MOLTEN, OIL -> 30; case SUPERHEATED -> 4; };
    }
    public int signalIntervalTicks() {
        return switch (tier) { case WATER -> 24; case MOLTEN, OIL -> 20; case SUPERHEATED -> 2; };
    }
    public static int maxResults(Tier tier) {
        return switch (tier) { case WATER -> 10; case MOLTEN, OIL -> 6; case SUPERHEATED -> 3; };
    }
    public List<ResourceKey<Structure>> structures() { return structures; }
    public Component label() { return Component.translatable(icon.toLanguageKey("block")); }
    public ResourceLocation iconId() { return icon; }
    public ItemStack icon() { return new ItemStack(BuiltInRegistries.ITEM.get(icon)); }
    public boolean matches(BlockState state) { return cores.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock())); }
    public static List<ScannerTarget> forTier(Tier tier) {
        return BY_TIER.getOrDefault(tier, List.of());
    }
    static ScannerTarget forStructure(ResourceLocation id) {
        return BY_STRUCTURE.get(id);
    }
    public static Optional<ScannerTarget> byId(String id) {
        // Oil availability can change when the common config is loaded.
        return id == null ? Optional.empty() : Optional.ofNullable(BY_ID.get(id)).filter(target -> target.tier.available());
    }
}
