package com.ourcreation.moltenventsplus.client.scanner;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Transformation;
import com.ourcreation.moltenventsplus.MoltenVentsPlus;
import com.ourcreation.moltenventsplus.registry.ScannerRegistry;
import com.ourcreation.moltenventsplus.scanner.ScannerTarget;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@EventBusSubscriber(modid = MoltenVentsPlus.MODID, value = Dist.CLIENT)
public final class SurveyorModel extends BakedModelWrapper<SimpleBakedModel> {
    private static final ModelResourceLocation RECEIVER = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(MoltenVentsPlus.MODID, "item/vent_surveyor_receiver"));
    private static final int ROTATION_MILLIS = 2_000;
    private static final int ROTATION_STEPS = 360;
    // Center of the fixed receiver post in baked model coordinates.
    private static final float PIVOT_X = 7.845f / 16;
    private static final float PIVOT_Z = 8f / 16;

    private final List<List<BakedQuad>> frames;
    private final List<BakedModel> renderPasses;
    private final BakedModel restingModel;
    private final BakedModel inventoryModel;
    private final int inventoryFacing;

    private SurveyorModel(SimpleBakedModel body, List<BakedQuad> receiverQuads,
                          Map<ScannerTarget, List<BakedQuad>> previews) {
        super(body);
        var bodyQuads = itemQuads(body);
        frames = bakeFrames(bodyQuads, receiverQuads);
        var preview = new CutoutPass(body, () -> previews.getOrDefault(ScannerClient.selectedTarget(), List.of()));
        renderPasses = List.of(this, preview);

        var stationaryQuads = new ArrayList<BakedQuad>(bodyQuads.size() + receiverQuads.size());
        stationaryQuads.addAll(bodyQuads);
        stationaryQuads.addAll(receiverQuads);
        var restingQuads = List.copyOf(stationaryQuads);
        restingModel = new CutoutPass(body, () -> restingQuads);

        // The standard orthographic GUI view only needs faces pointed toward the camera.
        var inventoryPose = new PoseStack();
        body.applyTransform(ItemDisplayContext.GUI, inventoryPose, false);
        inventoryFacing = facingMask(inventoryPose);
        var visibleQuads = stationaryQuads.stream()
                .filter(quad -> !isAxisAligned(quad) || (inventoryFacing & faceBit(quad.getDirection())) != 0)
                .toList();
        inventoryModel = new CutoutPass(body, () -> visibleQuads);
    }

    @SubscribeEvent
    public static void registerButtonColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, index) -> switch (index) {
            case 0, 1 -> 0xFF444444;
            default -> -1;
        }, ScannerRegistry.VENT_SCANNER.get());
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(RECEIVER);
    }

    @SubscribeEvent
    public static void bakeScanner(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        var receiver = models.get(RECEIVER);
        if (receiver == null) return;

        var id = ModelResourceLocation.inventory(ScannerRegistry.VENT_SCANNER.getId());
        models.computeIfPresent(id, (key, model) ->
                model instanceof SimpleBakedModel body
                        ? new SurveyorModel(body, itemQuads(receiver), bakePreviews(models))
                        : model);
    }

    private static List<BakedQuad> itemQuads(BakedModel model) {
        var random = RandomSource.create(42);
        var quads = new ArrayList<BakedQuad>();
        for (var direction : Direction.values()) {
            random.setSeed(42);
            quads.addAll(model.getQuads(null, direction, random));
        }
        random.setSeed(42);
        quads.addAll(model.getQuads(null, null, random));
        return List.copyOf(quads);
    }

    private static int facingMask(PoseStack pose) {
        var normal = pose.last().normal();
        return facingBit(normal.m02(), Direction.EAST, Direction.WEST)
                | facingBit(normal.m12(), Direction.UP, Direction.DOWN)
                | facingBit(normal.m22(), Direction.SOUTH, Direction.NORTH);
    }

    private static int facingBit(float component, Direction positive, Direction negative) {
        if (component == 0) return 0;
        return faceBit(component > 0 ? positive : negative);
    }

    private static int faceBit(Direction direction) {
        return 1 << direction.ordinal();
    }

    private static boolean isAxisAligned(BakedQuad quad) {
        // A resource pack can define slanted faces, which stay in the GUI mesh.
        int coordinate = switch (quad.getDirection().getAxis()) {
            case X -> 0;
            case Y -> 1;
            case Z -> 2;
        };
        int[] vertices = quad.getVertices();
        int stride = vertices.length / 4;
        float plane = Float.intBitsToFloat(vertices[coordinate]);
        for (int index = coordinate + stride; index < vertices.length; index += stride) {
            if (Float.intBitsToFloat(vertices[index]) != plane) return false;
        }
        return true;
    }

    private static Map<ScannerTarget, List<BakedQuad>> bakePreviews(Map<ModelResourceLocation, BakedModel> models) {
        var previews = new EnumMap<ScannerTarget, List<BakedQuad>>(ScannerTarget.class);
        for (var target : ScannerTarget.values()) {
            var icon = models.get(ModelResourceLocation.inventory(target.iconId()));
            if (icon == null) continue;

            var quads = new ArrayList<BakedQuad>();
            var random = RandomSource.create(42);
            for (var direction : List.of(Direction.UP, Direction.NORTH, Direction.EAST)) {
                var face = icon.getQuads(null, direction, random);
                for (int layer = 0; layer < face.size(); layer++) {
                    quads.add(projectPreviewFace(face.get(layer), layer));
                }
            }
            previews.put(target, List.copyOf(quads));
        }
        return previews;
    }

    private static BakedQuad projectPreviewFace(BakedQuad face, int layer) {
        // Flatten a three-quarter view into the glass. Separate each texture layer slightly for depth testing.
        var projection = new Matrix4f().translate(8f / 16, 9.3f / 16, 7.02f / 16 - layer * 0.00045f)
                .scale(0.075f, 0.080f, 0.006f).rotateX(-0.55f).rotateY(0.70f).translate(-0.5f, -0.5f, -0.5f);
        int brightness = switch (face.getDirection()) {
            case UP -> 0xFFFFFFFF;
            case NORTH -> 0xFFD6D6D6;
            default -> 0xFFADADAD;
        };
        var quad = QuadTransformers.applying(new Transformation(projection))
                .andThen(QuadTransformers.applyingColor(brightness))
                .andThen(QuadTransformers.settingMaxEmissivity())
                .process(face);
        return new BakedQuad(quad.getVertices(), -1, Direction.NORTH, quad.getSprite(), false, false);
    }

    private static final class CutoutPass extends BakedModelWrapper<SimpleBakedModel> {
        // The subscriber loads before client materials are registered. Resolve sheets only at model baking.
        private static final List<RenderType> CUTOUT = List.of(Sheets.cutoutBlockSheet());
        private final Supplier<List<BakedQuad>> quads;
        private final List<BakedModel> passes = List.of(this);

        private CutoutPass(SimpleBakedModel body, Supplier<List<BakedQuad>> quads) {
            super(body);
            this.quads = quads;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return side == null ? quads.get() : List.of();
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                       ModelData data, @Nullable RenderType renderType) {
            return getQuads(state, side, random);
        }

        @Override
        public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
            return CUTOUT;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return passes;
        }
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
        originalModel.applyTransform(context, pose, leftHand);
        if (context != ItemDisplayContext.GUI) return this;
        return facingMask(pose) == inventoryFacing ? inventoryModel : restingModel;
    }

    @Override
    public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        return renderPasses;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        return side == null ? animatedQuads() : List.of();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                   ModelData data, @Nullable RenderType renderType) {
        return getQuads(state, side, random);
    }

    private List<BakedQuad> animatedQuads() {
        long elapsed = Math.floorMod(Util.getMillis(), ROTATION_MILLIS);
        int step = (int) (elapsed * ROTATION_STEPS / ROTATION_MILLIS);
        return frames.get(step);
    }

    private static List<List<BakedQuad>> bakeFrames(List<BakedQuad> bodyQuads, List<BakedQuad> receiverQuads) {
        var frames = new ArrayList<List<BakedQuad>>(ROTATION_STEPS);
        for (int step = 0; step < ROTATION_STEPS; step++) {
            float angle = (float) (2 * Math.PI * step / ROTATION_STEPS);
            var rotation = new Matrix4f().translate(PIVOT_X, 0, PIVOT_Z)
                    .rotateY(angle).translate(-PIVOT_X, 0, -PIVOT_Z);
            var transformer = QuadTransformers.applying(new Transformation(rotation));
            var quads = new ArrayList<BakedQuad>(bodyQuads.size() + receiverQuads.size());
            quads.addAll(bodyQuads);
            for (var quad : receiverQuads) {
                var rotated = transformer.process(quad);
                quads.add(new BakedQuad(rotated.getVertices(), rotated.getTintIndex(),
                        Direction.rotate(rotation, quad.getDirection()), rotated.getSprite(),
                        rotated.isShade(), rotated.hasAmbientOcclusion()));
            }
            frames.add(List.copyOf(quads));
        }
        return List.copyOf(frames);
    }
}
