package com.simdilim.bot.menu;

import com.simdilim.bot.SimdilimBot;
import com.simdilim.bot.entity.BotEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.inventory.AbstractContainerMenu;

public class BotMenu extends AbstractContainerMenu {
    private final BotEntity bot;
    private int page;

    public BotMenu(int id, Inventory playerInventory, FriendlyByteBuf buf) {
        this(id, playerInventory, findBot(playerInventory, buf.readInt()));
    }

    public BotMenu(int id, Inventory playerInventory, BotEntity bot) {
        super(SimdilimBot.BOT_MENU.get(), id);
        this.bot = bot;

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(bot.getInventory(), column + row * 9,
                        8 + column * 18, 36 + row * 18) {
                    @Override
                    public boolean isActive() {
                        return page == 1;
                    }
                });
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(playerInventory, column + row * 9 + 9,
                        8 + column * 18, 103 + row * 18) {
                    @Override
                    public boolean isActive() {
                        return page == 1;
                    }
                });
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(playerInventory, column, 8 + column * 18, 161) {
                @Override
                public boolean isActive() {
                    return page == 1;
                }
            });
        }
    }

    private static BotEntity findBot(Inventory inventory, int id) {
        Level level = inventory.player.level();
        Entity entity = level.getEntity(id);
        return entity instanceof BotEntity bot ? bot : null;
    }

    public BotEntity getBot() {
        return bot;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getPage() {
        return page;
    }

    @Override
    public boolean stillValid(Player player) {
        return bot != null && bot.isAlive() && player.distanceToSqr(bot) <= 64.0D;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack original = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            original = stack.copy();
            if (index < 27) {
                if (!this.moveItemStackTo(stack, 27, this.slots.size(), true)) return ItemStack.EMPTY;
            } else if (!this.moveItemStackTo(stack, 0, 27, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return original;
    }
}
