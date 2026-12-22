package com.ourcreation.moltenventsplus.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ourcreation.moltenventsplus.registry.VentRegistry;
import com.ourcreation.moltenventsplus.vent.OilVent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.Optional;

public final class OilVentStructure extends Structure {
    private static final int MIN_DEPTH = 12;
    private static final int MAX_DEPTH = 28;
    private static final int VEIN_RADIUS = 3;
    private static final int VEIN_HEIGHT = 2;
    private static final int[][] SURFACE_OFFSETS = {{0, 0}, {4, 0}, {-4, 0}, {0, 4}, {0, -4},
            {4, 4}, {-4, -4}, {-4, 4}, {4, -4}};

    private static final Codec<OilVent> OIL = Codec.STRING.xmap(OilVent::valueOf, OilVent::name);
    public static final MapCodec<OilVentStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance), OIL.fieldOf("oil").forGetter(structure -> structure.oil)
    ).apply(instance, OilVentStructure::new));
    private final OilVent oil;

    private OilVentStructure(StructureSettings settings, OilVent oil) {
        super(settings);
        this.oil = oil;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!OilVent.enabled()) return Optional.empty();
        var chunk = context.chunkPos();
        var generator = context.chunkGenerator();
        var height = context.heightAccessor();
        var randomState = context.randomState();
        int minY = height.getMinBuildHeight() + VEIN_HEIGHT;
        int depthCount = MAX_DEPTH - MIN_DEPTH + 1;
        int preferredDepth = context.random().nextInt(depthCount);
        var host = oil.hostRock();

        for (var offset : SURFACE_OFFSETS) {
            int x = chunk.getMiddleBlockX() + offset[0];
            int z = chunk.getMiddleBlockZ() + offset[1];
            int surfaceY = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, height, randomState) - 1;
            var surfaceBiome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),
                    QuartPos.fromBlock(surfaceY), QuartPos.fromBlock(z), randomState.sampler());
            if (!context.validBiome().test(surfaceBiome)) continue;

            int floorY = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, height, randomState) - 1;
            var column = generator.getBaseColumn(x, z, height, randomState);
            for (int i = 0; i < depthCount; i++) {
                int y = floorY - MIN_DEPTH - (preferredDepth + i) % depthCount;
                if (y < minY || !canReplace(column.getBlock(y), host)
                        || !canReplace(column.getBlock(y - 1), host)
                        || !canReplace(column.getBlock(y + 1), host)) continue;

                // Minecraft checks the stub position's biome. The piece stores the buried core.
                var surface = new BlockPos(x, surfaceY, z);
                var origin = new BlockPos(x, y, z);
                return Optional.of(new GenerationStub(surface, builder -> builder.addPiece(new Piece(origin, oil))));
            }
        }
        return Optional.empty();
    }

    @Override
    public StructureType<?> type() { return VentRegistry.OIL_STRUCTURE.get(); }

    private static boolean canReplace(BlockState state, BlockState host) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(host.getBlock());
    }

    public static final class Piece extends StructurePiece implements VentOrigin {
        private final OilVent oil;
        private final BlockPos origin;
        private final boolean buried;

        @Override public BlockPos ventOrigin() { return origin; }

        Piece(BlockPos origin, OilVent oil) {
            super(VentRegistry.OIL_PIECE.get(), 0, BoundingBox.fromCorners(
                    origin.offset(-VEIN_RADIUS, -VEIN_HEIGHT, -VEIN_RADIUS),
                    origin.offset(VEIN_RADIUS, VEIN_HEIGHT, VEIN_RADIUS)));
            this.origin = origin.immutable();
            this.oil = oil;
            this.buried = true;
        }

        public Piece(CompoundTag tag) {
            super(VentRegistry.OIL_PIECE.get(), tag);
            this.origin = BlockPos.of(tag.getLong("Origin"));
            this.oil = OilVent.valueOf(tag.getString("Oil"));
            this.buried = tag.getBoolean("Buried");
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putLong("Origin", origin.asLong());
            tag.putString("Oil", oil.name());
            tag.putBoolean("Buried", buried);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager manager, ChunkGenerator generator,
                                RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
            // Older saved surface pieces can still be read, but no longer place new blocks.
            if (!buried || !OilVent.enabled() || !chunkBox.isInside(origin)) return;

            // Carving runs after the structure start is chosen. Require rock around the
            // saved core position so a cave or aquifer cannot expose a new vent.
            var host = oil.hostRock();
            if (!canReplace(level, origin, host)) return;
            for (var direction : Direction.values()) {
                if (!canReplace(level, origin.relative(direction), host)) return;
            }

            var shape = RandomSource.create(level.getSeed() ^ origin.asLong());
            boolean alongX = shape.nextBoolean();
            var vein = getBoundingBox();
            for (var pos : BlockPos.betweenClosed(vein.minX(), vein.minY(), vein.minZ(),
                    vein.maxX(), vein.maxY(), vein.maxZ())) {
                int dx = pos.getX() - origin.getX();
                int dy = pos.getY() - origin.getY();
                int dz = pos.getZ() - origin.getZ();
                int along = alongX ? dx : dz;
                int across = alongX ? dz : dx;
                double distance = along * along / 9.0 + (across * across + dy * dy) / 4.0;
                if (distance <= 0.9 + shape.nextDouble() * 0.35 && chunkBox.isInside(pos)
                        && !pos.equals(origin) && canReplace(level, pos, host)) {
                    level.setBlock(pos, host, 2);
                }
            }
            level.setBlock(origin, VentRegistry.ENTRIES.get(oil.id().getPath()).get().defaultBlockState(), 2);
        }

        private static boolean canReplace(WorldGenLevel level, BlockPos pos, BlockState host) {
            return level.getBlockEntity(pos) == null && OilVentStructure.canReplace(level.getBlockState(pos), host);
        }
    }
}
