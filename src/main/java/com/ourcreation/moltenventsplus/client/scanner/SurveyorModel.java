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

@EventBusSubscriber(modid = MoltenVentsPlus.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SurveyorModel extends BakedModelWrapper<SimpleBakedModel> {
    private static final ModelResourceLocation RECEIVER = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(MoltenVentsPlus.MODID, "item/vent_surveyor_receiver"));
    private static final int ROTATION_MILLIS = 2_000;
    private static final int FRAMES = 360;
    // Center of the fixed receiver post in baked model coordinates.
    private static final float PIVOT_X = 7.845f / 16;
    private static final float PIVOT_Z = 8f / 16;

    private final List<List<BakedQuad>> frames;
    private final List<BakedModel> renderPasses;

    private SurveyorModel(SimpleBakedModel body, List<List<BakedQuad>> receiverFrames,
                          Map<ScannerTarget, List<BakedQuad>> previews) {
        super(body);
        var bodyQuads = body.getQuads(null, null, RandomSource.create(42));
        frames = new ArrayList<>(FRAMES);
        for (var receiverQuads : receiverFrames) {
            var combined = new ArrayList<BakedQuad>(bodyQuads.size() + receiverQuads.size());
            combined.addAll(bodyQuads);
            combined.addAll(receiverQuads);
            frames.add(List.copyOf(combined));
        }
        renderPasses = List.of(this, new ScreenPreview(body, previews));
    }

    @SubscribeEvent
    public static void registerButtonColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, index) -> switch (index) {
            case 0, 1 -> 0xFF444444;
            default -> -1;
        }, ScannerRegistry.VENT_SCANNER.get());
    }

    @SubscribeEvent
    public static void registerReceiver(ModelEvent.RegisterAdditional event) {
        event.register(RECEIVER);
    }

    @SubscribeEvent
    public static void animateScanner(ModelEvent.ModifyBakingResult event) {
        var receiver = event.getModels().get(RECEIVER);
        if (receiver == null) return;

        var receiverQuads = receiver.getQuads(null, null, RandomSource.create(42));
        var receiverFrames = new ArrayList<List<BakedQuad>>(FRAMES);
        // Bake one-degree steps on resource reload to avoid transforming vertices during rendering.
        for (int frame = 0; frame < FRAMES; frame++) {
            float angle = (float) (2 * Math.PI * frame / FRAMES);
            var rotation = new Matrix4f().translate(PIVOT_X, 0, PIVOT_Z)
                    .rotateY(angle).translate(-PIVOT_X, 0, -PIVOT_Z);
            var transformer = QuadTransformers.applying(new Transformation(rotation));
            var quads = new ArrayList<BakedQuad>(receiverQuads.size());
            for (var quad : receiverQuads) {
                var rotated = transformer.process(quad);
                quads.add(new BakedQuad(rotated.getVertices(), rotated.getTintIndex(),
                        Direction.rotate(rotation, quad.getDirection()), rotated.getSprite(),
                        rotated.isShade(), rotated.hasAmbientOcclusion()));
            }
            receiverFrames.add(quads);
        }

        var id = ModelResourceLocation.inventory(ScannerRegistry.VENT_SCANNER.getId());
        event.getModels().computeIfPresent(id, (key, model) ->
                model instanceof SimpleBakedModel body
                        ? new SurveyorModel(body, receiverFrames, bakePreviews(event.getModels()))
                        : model);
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

    private static final class ScreenPreview extends BakedModelWrapper<SimpleBakedModel> {
        private final Map<ScannerTarget, List<BakedQuad>> previews;

        private ScreenPreview(SimpleBakedModel body, Map<ScannerTarget, List<BakedQuad>> previews) {
            super(body);
            this.previews = previews;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return side == null ? previews.getOrDefault(ScannerClient.selectedTarget(), List.of()) : List.of();
        }

        @Override
        public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
            return List.of(Sheets.cutoutBlockSheet());
        }
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
        originalModel.applyTransform(context, pose, leftHand);
        return this;
    }

    @Override
    public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        return renderPasses;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        return side == null ? currentFrame() : super.getQuads(state, side, random);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
                                   ModelData data, @Nullable RenderType renderType) {
        return side == null ? currentFrame() : super.getQuads(state, side, random, data, renderType);
    }

    private List<BakedQuad> currentFrame() {
        long elapsed = Math.floorMod(Util.getMillis(), ROTATION_MILLIS);
        return frames.get((int) (elapsed * FRAMES / ROTATION_MILLIS));
    }
}
