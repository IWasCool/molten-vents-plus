package com.ourcreation.moltenventsplus.worldgen;

import com.ourcreation.moltenventsplus.VentConfig;
import com.ourcreation.moltenventsplus.vent.OreStone;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class VentBiomeDistribution {
    private static final OreStone[] STONES = OreStone.values();
    private static final int COMMON_WEIGHT = 4;
    private static final int SECONDARY_WEIGHT = 2;
    private static final int NORMAL_WEIGHT = 1;

    private final ModConfigSpec.BooleanValue enabled;
    private final Map<OreStone, BiomeLists> lists = new EnumMap<>(OreStone.class);

    public VentBiomeDistribution(ModConfigSpec.Builder builder) {
        builder.comment("Biome preferences for Water, Molten, and Superheated vent materials.").push("biomeDistribution");
        enabled = builder.comment("Set false to restore the original biome-independent material selection.")
                .worldRestart().define("enabled", true);
        define(builder, OreStone.ASURINE,
                List.of("#minecraft:is_mountain", "#c:is_mountain", "biomesoplenty:crag",
                        "regions_unexplored:arid_mountains", "biomeswevegone:dacite_ridges",
                        "terralith:stony_spires", "wythers:cool_stony_peaks"),
                List.of("#minecraft:is_taiga", "minecraft:windswept_hills", "minecraft:windswept_gravelly_hills",
                        "clifftree:glacier_cliff"));
        define(builder, OreStone.VERIDIUM,
                List.of("#minecraft:is_jungle", "#c:is_jungle", "minecraft:lush_caves",
                        "biomesoplenty:rocky_rainforest", "regions_unexplored:bioshroom_caves",
                        "biomeswevegone:fragment_jungle", "terralith:amethyst_rainforest",
                        "wythers:lush_dripstone_caves"),
                List.of("#minecraft:is_forest", "#c:is_forest", "minecraft:warm_ocean",
                        "minecraft:lukewarm_ocean", "biomesoplenty:tropics", "clifftree:tropical_beach"));
        define(builder, OreStone.CRIMSITE,
                List.of("#c:is_plains", "#minecraft:is_forest", "#c:is_forest",
                        "minecraft:plains", "minecraft:sunflower_plains", "biomesoplenty:pasture",
                        "regions_unexplored:clover_plains", "biomeswevegone:amaranth_grassland",
                        "terralith:forested_highlands", "wythers:autumnal_plains"),
                List.of("#minecraft:is_mountain", "#c:is_mountain", "#minecraft:is_taiga",
                        "clifftree:sparse_forest"));
        define(builder, OreStone.OCHRUM,
                List.of("#minecraft:is_badlands", "#c:is_badlands", "#c:is_desert", "minecraft:desert",
                        "biomesoplenty:dryland", "regions_unexplored:saguaro_desert",
                        "biomeswevegone:rugged_badlands", "terralith:warped_mesa",
                        "clifftree:coniferous_badlands", "wythers:red_desert"),
                List.of("#minecraft:is_savanna", "#c:is_savanna", "regions_unexplored:outback"));
        define(builder, OreStone.SCORCHIA,
                List.of("#minecraft:is_taiga", "minecraft:windswept_hills", "minecraft:windswept_forest",
                        "minecraft:windswept_gravelly_hills", "biomesoplenty:coniferous_forest",
                        "regions_unexplored:blackwood_taiga", "biomeswevegone:frosted_taiga",
                        "terralith:birch_taiga", "clifftree:snowy_old_growth_taiga", "wythers:ancient_taiga"),
                List.of("#minecraft:is_forest", "#c:is_forest", "#minecraft:is_mountain", "#c:is_mountain"));
        define(builder, OreStone.SCORIA,
                List.of("#minecraft:is_badlands", "#c:is_badlands", "#c:is_desert", "minecraft:desert",
                        "biomesoplenty:cold_desert", "regions_unexplored:joshua_desert",
                        "biomeswevegone:windswept_desert", "terralith:white_mesa",
                        "clifftree:desert_cliff", "wythers:desert_pinnacles"),
                List.of("minecraft:stony_shore", "minecraft:windswept_savanna", "biomesoplenty:gravel_beach",
                        "regions_unexplored:chalk_cliffs", "terralith:rocky_shrubland", "wythers:calcite_coast"));
        builder.pop();
    }

    public boolean enabled() {
        return enabled.get();
    }

    /** Shared worldgen entry point for the optional Create: New World Core integration. */
    public static String selectMaterial(Holder<Biome> biome, RandomSource random) {
        return VentConfig.BIOME_DISTRIBUTION.choose(biome, random).id;
    }

    OreStone choose(Holder<Biome> biome, RandomSource random) {
        if (!enabled()) return uniform(random);
        int[] weights = new int[STONES.length];
        int total = 0;
        for (OreStone stone : STONES) {
            int weight = lists.get(stone).weight(biome);
            weights[stone.ordinal()] = weight;
            total += weight;
        }
        int roll = random.nextInt(total);
        for (OreStone stone : STONES) {
            roll -= weights[stone.ordinal()];
            if (roll < 0) return stone;
        }
        throw new IllegalStateException("Vent material roll exceeded its total weight");
    }

    static OreStone uniform(RandomSource random) {
        return STONES[random.nextInt(STONES.length)];
    }

    private void define(ModConfigSpec.Builder builder, OreStone stone, List<String> common, List<String> secondary) {
        builder.push(stone.id);
        lists.put(stone, new BiomeLists(
                defineList(builder, "common", common, "Biome IDs or #tags with weight 4."),
                defineList(builder, "secondary", secondary, "Biome IDs or #tags with weight 2."),
                defineList(builder, "excluded", List.of(),
                        "Biome IDs or #tags that override both lists and restore weight 1.")));
        builder.pop();
    }

    private static Selectors defineList(
            ModConfigSpec.Builder builder, String name, List<String> defaults, String comment) {
        return new Selectors(builder.comment(comment).worldRestart().defineListAllowEmpty(name, defaults,
                () -> "minecraft:plains", value -> value instanceof String entry && selectorId(entry) != null));
    }

    private static ResourceLocation selectorId(String entry) {
        String id = entry.startsWith("#") ? entry.substring(1) : entry;
        return id.indexOf(':') > 0 && !id.endsWith(":") ? ResourceLocation.tryParse(id) : null;
    }

    /** Share parsed IDs across generation threads, but resolve tag membership against the live biome. */
    private static final class Selectors {
        private record Parsed(List<String> source, List<Predicate<Holder<Biome>>> tests) {}

        private final ModConfigSpec.ConfigValue<List<? extends String>> config;
        private volatile Parsed parsed;

        Selectors(ModConfigSpec.ConfigValue<List<? extends String>> config) {
            this.config = config;
        }

        boolean matches(Holder<Biome> biome) {
            var entries = config.get();
            var current = parsed;
            if (current == null || !current.source.equals(entries)) {
                List<String> source = List.copyOf(entries);
                current = new Parsed(source, source.stream().map(Selectors::compile).toList());
                parsed = current;
            }
            for (var test : current.tests) if (test.test(biome)) return true;
            return false;
        }

        private static Predicate<Holder<Biome>> compile(String entry) {
            var id = selectorId(entry);
            if (id == null) return biome -> false;
            if (!entry.startsWith("#")) return biome -> biome.is(id);
            var tag = TagKey.create(Registries.BIOME, id);
            return biome -> biome.is(tag);
        }
    }

    private record BiomeLists(Selectors common, Selectors secondary, Selectors excluded) {
        int weight(Holder<Biome> biome) {
            if (excluded.matches(biome)) return NORMAL_WEIGHT;
            if (common.matches(biome)) return COMMON_WEIGHT;
            return secondary.matches(biome) ? SECONDARY_WEIGHT : NORMAL_WEIGHT;
        }
    }
}
