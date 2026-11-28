package org.sophia.slate_work.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import org.sophia.slate_work.GUI.Ghost3x3ScreenHandler;
import org.sophia.slate_work.SlateWork;

@EventBusSubscriber(modid = SlateWork.MOD_ID, value = Dist.CLIENT)
public final class Ghost3x3Screen extends AbstractContainerScreen<Ghost3x3ScreenHandler> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(SlateWork.MOD_ID, "textures/gui/crafting_loci.png");

    public Ghost3x3Screen(Ghost3x3ScreenHandler menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(SlateWork.GHOST_3X3_SCREEN.get(), Ghost3x3Screen::new);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        super.extractContents(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, playerInventoryTitle, (imageWidth - font.width(playerInventoryTitle)) / 2, 74, 0xFF404040, false);
    }
}
