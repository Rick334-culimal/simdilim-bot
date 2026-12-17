package com.simdilim.bot.entity;

import com.simdilim.bot.SimdilimBot;
import com.simdilim.bot.menu.BotMenu;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;

import java.util.Locale;

public class BotEntity extends PathfinderMob {
    private static final EntityDataAccessor<String> TASK =
            SynchedEntityData.defineId(BotEntity.class, EntityDataSerializers.STRING);

    private final SimpleContainer inventory = new SimpleContainer(27);
    private int actionCooldown;
    private Player owner;
    private String task = "";

    public BotEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setCanPickUpLoot(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.ARMOR, 0.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15D, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TASK, "");
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide && player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer,
                        new SimpleMenuProvider((id, inv, p) -> new BotMenu(id, inv, BotEntity.this),
                                Component.literal("Şimdilim Bot")),
                        buf -> buf.writeInt(this.getId()));
            }
            return InteractionResult.SUCCESS;
        }
        if (!level().isClientSide) {
            this.owner = player;
            player.sendSystemMessage(Component.literal("§bŞimdilim Bot: §fGörev bekleniyor."));
        }
        return InteractionResult.SUCCESS;
    }

    public SimpleContainer getInventory() {
        return inventory;
    }

    public void setTask(String task) {
        this.task = task.trim();
        this.entityData.set(TASK, this.task);
    }

    public String getTask() {
        return this.task.isEmpty() ? this.entityData.get(TASK) : this.task;
    }

    public void stopTask() {
        setTask("");
        if (owner != null) {
            owner.sendSystemMessage(Component.literal("§cBot durduruldu."));
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;

        autoEat();
        autoEquip();

        if (--actionCooldown >= 0) return;

        String command = getTask().toLowerCase(Locale.ROOT);
        if (command.isEmpty()) return;

        if (owner == null) {
            owner = level().getNearestPlayer(this, 16.0D);
        }

        if (command.contains("beni takip") || command.startsWith("follow") || command.contains("gel")) {
            if (owner != null) this.getNavigation().moveTo(owner, 1.15D);
        } else if (command.contains("dur") || command.startsWith("stop")) {
            stopTask();
        } else if (command.contains("öl") || command.contains("savaş") || command.contains("kill")) {
            attackNearestHostile();
        } else if (command.contains("elmas") || command.contains("demir") || command.contains("kömür") ||
                command.contains("altın") || command.contains("mine")) {
            mineNearbyOres(command);
        } else if (command.contains("ağaç") || command.contains("odun") || command.contains("cut")) {
            chopNearbyTree();
        } else if (command.contains("yemek") || command.contains("food") || command.contains("ev")) {
            collectNearbyItems();
        } else if (command.contains("bekle") || command.contains("guard")) {
            if (owner != null) this.getNavigation().moveTo(owner.blockPosition().getX(), owner.getY(), owner.blockPosition().getZ(), 0.8D);
        } else {
            exploreAround();
        }
        actionCooldown = 8;
    }

    private void autoEat() {
        if (this.getHealth() >= this.getMaxHealth() - 1.0F) return;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(Items.BREAD) || stack.is(Items.COOKED_BEEF) || stack.is(Items.COOKED_PORKCHOP) ||
                stack.is(Items.COOKED_CHICKEN) || stack.is(Items.COOKED_MUTTON) || stack.is(Items.COOKED_SALMON)) {
                this.heal(4.0F);
                stack.shrink(1);
                return;
            }
        }
    }

    private void autoEquip() {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.is(Items.WOODEN_SWORD) || stack.is(Items.STONE_SWORD) || stack.is(Items.IRON_SWORD) ||
                stack.is(Items.GOLDEN_SWORD) || stack.is(Items.DIAMOND_SWORD) || stack.is(Items.NETHERITE_SWORD)) {
                setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
            }
            if (stack.is(Items.SHIELD)) setItemSlot(EquipmentSlot.OFFHAND, stack.copy());
            if (stack.is(Items.DIAMOND_HELMET) || stack.is(Items.IRON_HELMET) || stack.is(Items.NETHERITE_HELMET)) setItemSlot(EquipmentSlot.HEAD, stack.copy());
            if (stack.is(Items.DIAMOND_CHESTPLATE) || stack.is(Items.IRON_CHESTPLATE) || stack.is(Items.NETHERITE_CHESTPLATE)) setItemSlot(EquipmentSlot.CHEST, stack.copy());
            if (stack.is(Items.DIAMOND_LEGGINGS) || stack.is(Items.IRON_LEGGINGS) || stack.is(Items.NETHERITE_LEGGINGS)) setItemSlot(EquipmentSlot.LEGS, stack.copy());
            if (stack.is(Items.DIAMOND_BOOTS) || stack.is(Items.IRON_BOOTS) || stack.is(Items.NETHERITE_BOOTS)) setItemSlot(EquipmentSlot.FEET, stack.copy());
        }
    }

    private void collectNearbyItems() {
        level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                this.getBoundingBox().inflate(12.0D),
                item -> true).stream().findFirst().ifPresent(item -> {
                    this.getNavigation().moveTo(item, 1.15D);
                    if (this.distanceToSqr(item) < 3.0D) {
                        for (int i = 0; i < inventory.getContainerSize(); i++) {
                            if (inventory.getItem(i).isEmpty()) {
                                inventory.setItem(i, item.getItem().copy());
                                item.discard();
                                break;
                            }
                        }
                    }
                });
    }

    private void attackNearestHostile() {
        level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(18.0D),
                entity -> entity != this && !(entity instanceof Player) && entity.isAlive())
                .stream().min((a, b) -> Double.compare(distanceToSqr(a), distanceToSqr(b)))
                .ifPresent(target -> {
                    this.getNavigation().moveTo(target, 1.25D);
                    if (distanceToSqr(target) < 5.0D) this.doHurtTarget(target);
                });
    }

    private void mineNearbyOres(String command) {
        net.minecraft.world.level.block.Block target = net.minecraft.world.level.block.Blocks.IRON_ORE;
        if (command.contains("elmas")) target = net.minecraft.world.level.block.Blocks.DIAMOND_ORE;
        if (command.contains("kömür")) target = net.minecraft.world.level.block.Blocks.COAL_ORE;
        if (command.contains("altın")) target = net.minecraft.world.level.block.Blocks.GOLD_ORE;
        breakBlockNear(target);
    }

    private void chopNearbyTree() {
        breakBlockNear(net.minecraft.world.level.block.Blocks.OAK_LOG);
    }

    private void breakBlockNear(net.minecraft.world.level.block.Block wanted) {
        net.minecraft.core.BlockPos found = null;
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(
                blockPosition().offset(-8, -4, -8), blockPosition().offset(8, 8, 8))) {
            if (level().getBlockState(pos).getBlock() == wanted) {
                found = pos.immutable();
                break;
            }
        }
        if (found == null) return;
        this.getNavigation().moveTo(found.getX() + 0.5D, found.getY(), found.getZ() + 0.5D, 1.1D);
        if (distanceToSqr(Vec3.atCenterOf(found)) < 16.0D) {
            level().destroyBlock(found, true);
        }
    }

    private void exploreAround() {
        if (owner != null) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double x = owner.getX() + Math.cos(angle) * 6.0D;
            double z = owner.getZ() + Math.sin(angle) * 6.0D;
            this.getNavigation().moveTo(x, owner.getY(), z, 0.9D);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Task", getTask());
        CompoundTag inventoryTag = new CompoundTag();
        inventoryTag.put("Items", inventory.createTag());
        tag.put("BotInventory", inventoryTag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setTask(tag.getString("Task"));
        if (tag.contains("BotInventory")) {
            CompoundTag inventoryTag = tag.getCompound("BotInventory");
            inventory.fromTag(inventoryTag.getList("Items", 10));
        }
    }
}
