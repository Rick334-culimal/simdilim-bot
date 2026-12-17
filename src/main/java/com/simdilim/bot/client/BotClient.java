package com.simdilim.bot.client;

import com.simdilim.bot.SimdilimBot;
import com.simdilim.bot.menu.BotMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = SimdilimBot.MOD_ID, value = Dist.CLIENT)
public class BotClient {
    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(SimdilimBot.BOT_MENU.get(), BotScreen::new));
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SimdilimBot.BOT.get(), BotRenderer::new);
    }

    public static class BotRenderState extends ZombieRenderState {
    }

    public static class BotRenderer extends HumanoidMobRenderer<com.simdilim.bot.entity.BotEntity,
            BotRenderState, HumanoidModel<BotRenderState>> {
        private static final Identifier TEXTURE =
                Identifier.fromNamespaceAndPath(SimdilimBot.MOD_ID, "textures/entity/bot.png");

        public BotRenderer(EntityRendererProvider.Context context) {
            super(context,
                    new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)),
                    0.5F);

            ArmorModelSet<HumanoidModel<BotRenderState>> armor =
                    ArmorModelSet.bake(ModelLayers.ZOMBIE_ARMOR,
                            context.getModelSet(),
                            HumanoidModel::new);
            this.addLayer(new HumanoidArmorLayer<>(this, armor, context.getEquipmentRenderer()));
        }

        @Override
        public BotRenderState createRenderState() {
            return new BotRenderState();
        }

        @Override
        public void extractRenderState(com.simdilim.bot.entity.BotEntity entity,
                                       BotRenderState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
        }

        @Override
        public Identifier getTextureLocation(BotRenderState state) {
            return TEXTURE;
        }
    }

    public static class BotScreen extends AbstractContainerScreen<BotMenu> {
        private EditBox command;

        public BotScreen(BotMenu menu, net.minecraft.world.entity.player.Inventory inventory, Component title) {
            super(menu, inventory, title);
            this.imageHeight = 185;
        }

        @Override
        protected void init() {
            super.init();
            this.command = new EditBox(this.font, this.leftPos + 8, this.topPos + 8, 115, 18,
                    Component.translatable("screen.simdilim_bot.command"));
            this.command.setHint(Component.literal("örn: ağac kes"));
            this.command.setMaxLength(256);
            this.addRenderableWidget(this.command);

            this.addRenderableWidget(Button.builder(Component.translatable("screen.simdilim_bot.execute"),
                    button -> execute()).bounds(this.leftPos + 127, this.topPos + 7, 41, 20).build());

            this.addRenderableWidget(Button.builder(Component.translatable("screen.simdilim_bot.stop"),
                    button -> stop()).bounds(this.leftPos + 127, this.topPos + 29, 41, 20).build());
        }

        private void execute() {
            String text = this.command.getValue().trim();
            if (text.isEmpty()) return;
            if (this.minecraft != null && this.minecraft.player != null) {
                this.minecraft.player.connection.sendCommand("bot command " + menu.getBot().getId() + " " + text);
            }
        }

        private void stop() {
            if (this.minecraft != null && this.minecraft.player != null) {
                this.minecraft.player.connection.sendCommand("bot stop " + menu.getBot().getId());
            }
        }

        @Override
        protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
            graphics.fill(this.leftPos, this.topPos, this.leftPos + this.imageWidth,
                    this.topPos + this.imageHeight, 0xFF202A33);
            graphics.fill(this.leftPos + 3, this.topPos + 3, this.leftPos + this.imageWidth - 3,
                    this.topPos + this.imageHeight - 3, 0xFFCED8DE);
        }

        @Override
        protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
            graphics.drawString(this.font, this.title, 8, 92, 0x404040, false);
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            graphics.drawString(this.font,
                    "§nBot komutu",
                    this.leftPos + 8, this.topPos + 29, 0x404040, false);
        }
    }
}
