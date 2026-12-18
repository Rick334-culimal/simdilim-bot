package com.simdilim.bot.client;

import com.simdilim.bot.SimdilimBot;
import com.simdilim.bot.entity.BotEntity;
import com.simdilim.bot.menu.BotMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;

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
        private final List<ButtonView> buttonViews = new ArrayList<>();
        private int selectedInventorySlot = -1;
        private int selectedTask;

        private record ButtonView(int x, int y, Item icon, String label) {}

        public BotScreen(BotMenu menu, net.minecraft.world.entity.player.Inventory inventory, Component title) {
            super(menu, inventory, title);
            this.imageWidth = 300;
            this.imageHeight = 230;
        }

        @Override
        protected void init() {
            super.init();
            buttonViews.clear();
            this.menu.setPage(this.menu.getPage());
            switch (this.menu.getPage()) {
                case 1 -> initInventoryPage();
                case 2 -> initTasksPage();
                default -> initMainPage();
            }
        }

        private void initMainPage() {
            addButton("TAKİP ET", Items.COMPASS, 12, 46, 132, 34,
                    () -> sendBotCommand("control", "follow"));
            addButton("BEKLE", Items.CLOCK, 156, 46, 132, 34,
                    () -> sendBotCommand("control", "wait"));
            addButton("ENVANTER", Items.CHEST, 12, 88, 132, 34,
                    () -> changePage(1));
            addButton("GÖREVLER", Items.WRITABLE_BOOK, 156, 88, 132, 34,
                    () -> changePage(2));
            addButton("MOD", Items.REDSTONE_TORCH, 12, 130, 132, 34,
                    () -> sendBotCommand("control", "mode"));
            addButton("KAPAT", Items.BARRIER, 156, 130, 132, 34,
                    () -> onClose());
            this.command = new EditBox(this.font, this.leftPos + 12, this.topPos + 181, 216, 20,
                    Component.translatable("screen.simdilim_bot.command"));
            this.command.setHint(Component.literal("Komut yaz: ağaç kes"));
            this.command.setMaxLength(128);
            this.addRenderableWidget(this.command);
            addButton("GÖNDER", Items.PAPER, 234, 180, 54, 22, this::execute);
        }

        private void initInventoryPage() {
            addButton("EŞYALARI AL", Items.HOPPER, 172, 119, 116, 24,
                    () -> transferSelected("take"));
            addButton("EŞYALARI BIRAK", Items.DROPPER, 172, 148, 116, 24,
                    () -> transferSelected("drop"));
            addButton("YENİLE", Items.COMPASS, 172, 177, 116, 24,
                    () -> rebuildPage());
            addButton("GERİ", Items.ARROW, 172, 206, 116, 20,
                    () -> changePage(0));
        }

        private void initTasksPage() {
            int woodProgress = Math.min(menu.getBot().getWoodCount(), 32);
            int stoneProgress = Math.min(menu.getBot().getStoneCount(), 64);
            String[] labels = {"ODUN TOPLA  " + woodProgress + "/32",
                    "TAŞ KAZ  " + stoneProgress + "/64", "EVE DÖN"};
            Item[] icons = {Items.OAK_LOG, Items.STONE, Items.OAK_DOOR};
            for (int i = 0; i < labels.length; i++) {
                final int task = i;
                addButton(labels[i], icons[i], 12, 45 + i * 36, 276, 30,
                        () -> selectedTask = task);
            }
            addButton("GÖREV BAŞLAT", Items.LIME_DYE, 12, 157, 132, 30,
                    this::startSelectedTask);
            addButton("GÖREVİ DURDUR", Items.RED_DYE, 156, 157, 132, 30,
                    () -> sendBotCommand("control", "stop"));
            addButton("GERİ", Items.ARROW, 12, 193, 276, 26,
                    () -> changePage(0));
        }

        private void addButton(String label, Item icon, int x, int y, int width, int height, Runnable action) {
            this.addRenderableWidget(Button.builder(Component.empty(), button -> {
                if (this.minecraft != null && this.minecraft.player != null) {
                    this.minecraft.player.playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(),
                            0.35F, 1.0F);
                }
                action.run();
            }).bounds(this.leftPos + x, this.topPos + y, width, height).build());
            buttonViews.add(new ButtonView(x, y, icon, label));
        }

        private void changePage(int page) {
            this.menu.setPage(page);
            this.clearWidgets();
            init();
        }

        private void rebuildPage() {
            this.clearWidgets();
            init();
        }

        private void execute() {
            String text = this.command.getValue().trim();
            if (!text.isEmpty()) sendBotCommand("command", text);
        }

        private void startSelectedTask() {
            String task = switch (selectedTask) {
                case 1 -> "stone";
                case 2 -> "home";
                default -> "wood";
            };
            sendBotCommand("task", task);
        }

        private void transferSelected(String action) {
            if (selectedInventorySlot < 0) {
                message("Önce bot envanterinden bir eşya seç.");
                return;
            }
            if (this.minecraft != null && this.minecraft.player != null) {
                this.minecraft.player.connection.sendCommand("bot transfer " + menu.getBot().getId() + " "
                        + selectedInventorySlot + " " + action);
            }
        }

        private void sendBotCommand(String root, String value) {
            if (this.minecraft != null && this.minecraft.player != null) {
                String command = root.equals("command")
                        ? "bot command " + menu.getBot().getId() + " " + value
                        : root.equals("task")
                        ? "bot task " + menu.getBot().getId() + " " + value
                        : "bot control " + menu.getBot().getId() + " " + value;
                this.minecraft.player.connection.sendCommand(command);
            }
        }

        private void message(String text) {
            if (this.minecraft != null && this.minecraft.player != null) {
                this.minecraft.player.displayClientMessage(Component.literal(text), false);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (this.menu.getPage() == 1) {
                int localX = (int) mouseX - this.leftPos - 8;
                int localY = (int) mouseY - this.topPos - 36;
                if (localX >= 0 && localX < 162 && localY >= 0 && localY < 54) {
                    int column = localX / 18;
                    int row = localY / 18;
                    if (column < 9 && row < 3) {
                        selectedInventorySlot = row * 9 + column;
                        return true;
                    }
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
            graphics.fill(leftPos - 1, topPos - 1, leftPos + imageWidth + 1, topPos + imageHeight + 1, 0xFF00E5C7);
            graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF101820);
            graphics.fill(leftPos + 4, topPos + 4, leftPos + imageWidth - 4, topPos + imageHeight - 4, 0xFF192630);
            graphics.fill(leftPos + 4, topPos + 4, leftPos + imageWidth - 4, topPos + 30, 0xFF223440);

            if (menu.getPage() == 1 && selectedInventorySlot >= 0) {
                int x = leftPos + 8 + (selectedInventorySlot % 9) * 18;
                int y = topPos + 36 + (selectedInventorySlot / 9) * 18;
                graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF00E5C7);
            }
        }

        @Override
        protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            String title = switch (menu.getPage()) {
                case 1 -> "BOT ENVANTERİ";
                case 2 -> "BOT GÖREV MERKEZİ";
                default -> "SIMDILIM BOT";
            };
            graphics.drawString(font, title, leftPos + 12, topPos + 12, 0xFFFFFFFF, false);
            if (menu.getBot() != null) {
                graphics.drawString(font, menu.getBot().getStatusText(), leftPos + 172,
                        topPos + 14, 0xFF00E5C7, false);
            }
            for (ButtonView view : buttonViews) {
                int x = leftPos + view.x();
                int y = topPos + view.y();
                graphics.renderItem(new ItemStack(view.icon()), x + 7, y + (view.label().equals("GÖNDER") ? 3 : 7));
                String label = view.label();
                if (menu.getPage() == 2 && label.startsWith("ODUN TOPLA")) {
                    label = "ODUN TOPLA  " + Math.min(menu.getBot().getWoodCount(), 32) + "/32";
                } else if (menu.getPage() == 2 && label.startsWith("TAŞ KAZ")) {
                    label = "TAŞ KAZ  " + Math.min(menu.getBot().getStoneCount(), 64) + "/64";
                }
                graphics.drawString(font, label, x + 29, y + 10, 0xFFFFFFFF, false);
            }
            if (menu.getPage() == 2 && selectedTask < 3) {
                int y = topPos + 45 + selectedTask * 36;
                graphics.fill(leftPos + 10, y - 2, leftPos + 290, y, 0xFF00E5C7);
                graphics.fill(leftPos + 10, y + 29, leftPos + 290, y + 31, 0xFF00E5C7);
            }
            if (menu.getPage() == 1 && selectedInventorySlot >= 0) {
                int x = leftPos + 8 + (selectedInventorySlot % 9) * 18;
                int y = topPos + 36 + (selectedInventorySlot / 9) * 18;
                graphics.fill(x - 1, y - 1, x + 17, y, 0xFF00E5C7);
                graphics.fill(x - 1, y + 16, x + 17, y + 17, 0xFF00E5C7);
                graphics.fill(x - 1, y, x, y + 16, 0xFF00E5C7);
                graphics.fill(x + 16, y, x + 17, y + 16, 0xFF00E5C7);
            }
            if (menu.getPage() == 1) {
                graphics.drawString(font, "BOT", leftPos + 8, topPos + 25, 0xFF00E5C7, false);
                graphics.drawString(font, "OYUNCU ENVANTERİ", leftPos + 8, topPos + 91, 0xFFAABBC5, false);
                renderBotPreview(graphics, partialTick);
                renderEquipmentSlots(graphics, mouseX, mouseY);
                graphics.drawString(font, "Seçili yuva: " + (selectedInventorySlot + 1),
                        leftPos + 172, topPos + 110, 0xFFAABBC5, false);
            } else if (menu.getPage() == 2) {
                graphics.drawString(font, "Odun ve taş görevleri bot envanterine toplar.",
                        leftPos + 12, topPos + 155, 0xFFAABBC5, false);
            } else if (menu.getBot() != null) {
                graphics.drawString(font, "Kalp: " + (int) Math.ceil(menu.getBot().getHealth() / 2.0F)
                                + "/20   Açlık: " + menu.getBot().getHunger() + "/20",
                        leftPos + 12, topPos + 165, 0xFFAABBC5, false);
            }
        }

        private void renderBotPreview(GuiGraphics graphics, float partialTick) {
            if (menu.getBot() == null || Minecraft.getInstance().level == null) return;
            graphics.fill(leftPos + 176, topPos + 35, leftPos + 284, topPos + 91, 0xFF223440);
            graphics.nextStratum();
            graphics.enableScissor(leftPos + 176, topPos + 35, leftPos + 284, topPos + 91);
            EntityRenderer<? super BotEntity, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher()
                    .getRenderer(menu.getBot());
            var state = renderer.createRenderState(menu.getBot(), partialTick);
            state.shadowPieces.clear();
            state.outlineColor = 0;
            state.lightCoords = 15728880;
            graphics.submitEntityRenderState(state, 34.0F,
                    new Vector3f(0.0F, state.boundingBoxHeight / 2.0F, 0.0F),
                    new Quaternionf().rotationZ((float) Math.PI),
                    new Quaternionf(),
                    leftPos + 176, topPos + 35, leftPos + 284, topPos + 91);
            graphics.disableScissor();
            graphics.nextStratum();
        }

        private void renderEquipmentSlots(GuiGraphics graphics, int mouseX, int mouseY) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                    EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
            for (int i = 0; i < slots.length; i++) {
                int x = leftPos + 176 + i * 18;
                int y = topPos + 93;
                graphics.fill(x, y, x + 17, y + 17, 0xFF101820);
                graphics.fill(x, y, x + 17, y + 1, 0xFF00E5C7);
                ItemStack stack = menu.getBot().getItemBySlot(slots[i]);
                if (!stack.isEmpty()) graphics.renderItem(stack, x, y);
                if (mouseX >= x && mouseX < x + 17 && mouseY >= y && mouseY < y + 17) {
                    if (stack.isEmpty()) graphics.renderTooltip(font, Component.literal(slots[i].getName()), mouseX, mouseY);
                    else graphics.renderTooltip(font, stack, mouseX, mouseY);
                }
            }
        }
    }
}
