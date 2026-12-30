package org.sophia.slate_work.client.render;

import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.sophia.slate_work.SlateWork;
import org.sophia.slate_work.blocks.entities.HotbarLociEntity;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = SlateWork.MOD_ID, value = Dist.CLIENT)
public final class HotbarLociRenderer implements BlockEntityRenderer<HotbarLociEntity, HotbarLociRenderer.State> {
    private final ItemModelResolver models;

    public HotbarLociRenderer(BlockEntityRendererProvider.Context context) { models = context.itemModelResolver(); }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SlateWork.HOTBAR_ENTITY.get(), HotbarLociRenderer::new);
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(HotbarLociEntity entity, State state, float partialTicks, Vec3 camera,
                                              ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTicks, camera, breaking);
        var level = entity.getLevel();
        state.items.clear();
        if (level == null) return;
        var block = entity.getBlockState();
        state.facing = block.getValue(BlockStateProperties.FACING);
        state.speed = block.getValue(BlockCircleComponent.ENERGIZED) ? 5 : 2;
        state.time = (level.getGameTime() + partialTicks) * state.speed;
        for (int slot = 0; slot < HotbarLociEntity.SLOT_COUNT; slot++) {
            var stack = entity.items().getItem(slot);
            if (stack.isEmpty()) continue;
            var render = new ItemStackRenderState();
            models.updateForTopItem(render, stack, ItemDisplayContext.GROUND, level, null, slot);
            state.items.add(new DisplayItem(render, slot == entity.selected()));
        }
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector submit, CameraRenderState camera) {
        if (state.items.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.rotate(state.facing.getRotation());
        double spacing = Math.TAU / state.items.size();
        double radius = 0.75 * (1 / spacing - 0.15);
        double height = 0.3 + Math.sin(state.time / 10) / (10 + state.speed);
        for (int index = 0; index < state.items.size(); index++) {
            var item = state.items.get(index);
            double angle = Math.toRadians(state.time) + spacing * index;
            pose.pushPose();
            pose.translate(Math.sin(angle) * radius, height + (item.selected ? 0.15 : 0), Math.cos(angle) * radius);
            float scale = item.selected ? 0.9f : 0.75f;
            pose.scale(scale, scale, scale);
            item.render.submit(pose, submit, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    public static final class State extends BlockEntityRenderState {
        private final List<DisplayItem> items = new ArrayList<>();
        private Direction facing = Direction.UP;
        private int speed;
        private double time;
    }

    private record DisplayItem(ItemStackRenderState render, boolean selected) {}
}
