package com.simdilim.bot.entity;

import com.mojang.logging.LogUtils;
import com.simdilim.bot.menu.BotMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.SimpleMenuProvider;

import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;

public class BotEntity extends Monster implements Enemy {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final EntityDataAccessor<String> TASK =
            SynchedEntityData.defineId(BotEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> MODE =
            SynchedEntityData.defineId(BotEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> TASK_COMPLETE =
            SynchedEntityData.defineId(BotEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> HUNGER =
            SynchedEntityData.defineId(BotEntity.class, EntityDataSerializers.INT);

    private final SimpleContainer inventory = new SimpleContainer(27);
    private int actionCooldown;
    private Player owner;
    private UUID ownerUuid;
    private String task = "";
    private String mode = "wait";
    private String taskType = "";
    private boolean taskComplete;
    private BlockPos homePosition;
    private int lastDamageTick = -1000;
    private int regenCooldown;
    private boolean helmetAllowed = true;
    private boolean chestAllowed = true;
    private boolean leggingsAllowed = true;
    private boolean bootsAllowed = true;
    private boolean swordAllowed = true;
    private boolean pickaxeAllowed = true;
    private boolean axeAllowed = true;
    private boolean shieldAllowed = true;
    private boolean foodAllowed = true;
    private boolean bestArmor = true;
    private boolean bestWeapon = true;
    private boolean bestTools = true;
    private String deathPolicy = "drop";
    private int customTarget = 32;
    private String customItem = "oak_log";
    private int taskPriority;
    private BlockPos excavationStart;
    private int excavationWidth = 4;
    private int excavationLength = 4;
    private int excavationHeight = 4;
    private int excavationProgress;

    public BotEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setCanPickUpLoot(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.ARMOR, 0.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15D, true));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Monster.class, true));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TASK, "");
        builder.define(MODE, "wait");
        builder.define(TASK_COMPLETE, false);
        builder.define(HUNGER, 20);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide()) {
            if (!claimOrIsOwner(player)) {
                player.displayClientMessage(Component.literal("§cBu bot başka bir oyuncuya ait."), true);
                return InteractionResult.FAIL;
            }
            if (homePosition == null) homePosition = blockPosition();
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.openMenu(
                        new SimpleMenuProvider((id, inv, p) -> new BotMenu(id, inv, BotEntity.this),
                                Component.literal("Şimdilim Bot")),
                        buf -> buf.writeInt(this.getId()));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.SUCCESS;
    }

    public SimpleContainer getInventory() {
        return inventory;
    }

    public void setOwner(Player owner) {
        if (claimOrIsOwner(owner)) this.owner = owner;
    }

    public boolean claimOrIsOwner(Player player) {
        if (ownerUuid == null) ownerUuid = player.getUUID();
        if (!ownerUuid.equals(player.getUUID())) return false;
        owner = player;
        return true;
    }

    public void setTask(String task) {
        this.task = task.trim();
        this.taskType = "";
        this.taskComplete = false;
        this.mode = "task";
        syncState();
    }

    public String getTask() {
        return this.task.isEmpty() ? this.entityData.get(TASK) : this.task;
    }

    public void stopTask() {
        setTask("");
        taskType = "";
        taskComplete = false;
        mode = "wait";
        syncState();
        getNavigation().stop();
        if (owner != null) {
            owner.displayClientMessage(Component.literal("§cBot durduruldu."), false);
        }
    }

    public void setMode(String mode) {
        this.mode = mode;
        this.taskType = "";
        this.task = "";
        this.taskComplete = false;
        this.entityData.set(TASK, "");
        syncState();
        if (mode.equals("wait")) getNavigation().stop();
    }

    public void startTask(String type) {
        this.taskType = type;
        this.task = type;
        this.taskComplete = false;
        this.mode = type.equals("home") ? "home" : "task";
        syncState();
    }

    public void setCustomTask(String item, int target, int priority) {
        customItem = item == null || item.isBlank() ? "oak_log" : item.trim().toLowerCase(Locale.ROOT);
        customTarget = Math.max(1, Math.min(100000, target));
        taskPriority = Math.max(0, priority);
        taskType = "custom";
        task = customItem;
        taskComplete = false;
        mode = "task";
        syncState();
    }

    public int getCustomTarget() { return customTarget; }
    public String getCustomItem() { return customItem; }

    public void configureExcavation(int width, int length, int height) {
        excavationWidth = Math.max(1, Math.min(128, width));
        excavationLength = Math.max(1, Math.min(128, length));
        excavationHeight = Math.max(1, Math.min(64, height));
        excavationStart = blockPosition();
        excavationProgress = 0;
    }

    public int getExcavationProgress() { return excavationProgress; }
    public int getExcavationWidth() { return excavationWidth; }
    public int getExcavationLength() { return excavationLength; }
    public int getExcavationHeight() { return excavationHeight; }

    public void startExcavation() {
        if (excavationStart == null) excavationStart = blockPosition();
        taskType = "excavate";
        task = "excavate";
        taskComplete = false;
        mode = "task";
        syncState();
    }

    public void stopExcavation() {
        stopTask();
        excavationProgress = 0;
    }

    public String getStatusText() {
        if (entityData.get(TASK_COMPLETE)) return "Görev tamamlandı";
        if (isInventoryFull()) return "Envanter dolu";
        String currentMode = entityData.get(MODE);
        if (currentMode.equals("follow")) return "Oyuncuyu takip ediyor";
        if (currentMode.equals("wait")) return "Bekliyor";
        if (currentMode.equals("home")) return "Eve dönüyor";
        if (currentMode.equals("task")) {
            String currentTask = entityData.get(TASK);
            return currentTask.isEmpty() ? "Görev yapıyor" : "Görev: " + currentTask;
        }
        return "Aktif";
    }

    public String getMode() {
        return entityData.get(MODE);
    }

    public int getHunger() {
        return entityData.get(HUNGER);
    }

    public boolean isHelmetAllowed() { return helmetAllowed; }
    public boolean isChestAllowed() { return chestAllowed; }
    public boolean isLeggingsAllowed() { return leggingsAllowed; }
    public boolean isBootsAllowed() { return bootsAllowed; }
    public boolean isSwordAllowed() { return swordAllowed; }
    public boolean isPickaxeAllowed() { return pickaxeAllowed; }
    public boolean isAxeAllowed() { return axeAllowed; }
    public boolean isShieldAllowed() { return shieldAllowed; }
    public boolean isFoodAllowed() { return foodAllowed; }
    public boolean isBestArmor() { return bestArmor; }
    public boolean isBestWeapon() { return bestWeapon; }
    public boolean isBestTools() { return bestTools; }
    public String getDeathPolicy() { return deathPolicy; }

    public void setEquipmentSetting(String setting, boolean value) {
        switch (setting) {
            case "helmet" -> helmetAllowed = value;
            case "chest" -> chestAllowed = value;
            case "leggings" -> leggingsAllowed = value;
            case "boots" -> bootsAllowed = value;
            case "sword" -> swordAllowed = value;
            case "pickaxe" -> pickaxeAllowed = value;
            case "axe" -> axeAllowed = value;
            case "shield" -> shieldAllowed = value;
            case "food" -> foodAllowed = value;
            case "bestArmor" -> bestArmor = value;
            case "bestWeapon" -> bestWeapon = value;
            case "bestTools" -> bestTools = value;
        }
    }

    public void toggleEquipmentSetting(String setting) {
        boolean current = switch (setting) {
            case "helmet" -> helmetAllowed;
            case "chest" -> chestAllowed;
            case "leggings" -> leggingsAllowed;
            case "boots" -> bootsAllowed;
            case "sword" -> swordAllowed;
            case "pickaxe" -> pickaxeAllowed;
            case "axe" -> axeAllowed;
            case "shield" -> shieldAllowed;
            case "food" -> foodAllowed;
            case "bestArmor" -> bestArmor;
            case "bestWeapon" -> bestWeapon;
            case "bestTools" -> bestTools;
            default -> true;
        };
        setEquipmentSetting(setting, !current);
        if (owner != null) owner.displayClientMessage(
                Component.literal(setting + ": " + (!current ? "AÇIK" : "KAPALI")), false);
    }

    public void setDeathPolicy(String policy) {
        deathPolicy = switch (policy) {
            case "keep", "selected" -> policy;
            default -> "drop";
        };
    }

    private void syncState() {
        entityData.set(TASK, task);
        entityData.set(MODE, mode);
        entityData.set(TASK_COMPLETE, taskComplete);
    }

    public int getTaskProgress() {
        if (taskType.equals("wood")) return countWood();
        if (taskType.equals("stone")) return countStone();
        if (taskType.equals("custom")) return countCustomItem();
        return 0;
    }

    public int getWoodCount() {
        return countWood();
    }

    public int getStoneCount() {
        return countStone();
    }

    public int getTaskTarget() {
        if (taskType.equals("wood")) return 32;
        if (taskType.equals("stone")) return 64;
        if (taskType.equals("custom")) return customTarget;
        return 1;
    }

    private boolean isInventoryFull() {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || stack.getCount() < stack.getMaxStackSize()) return false;
        }
        return true;
    }

    public boolean transferToPlayer(Player player, int slot) {
        if (slot < 0 || slot >= inventory.getContainerSize()) return false;
        ItemStack stack = inventory.getItem(slot);
        if (stack.isEmpty()) return false;
        ItemStack moving = stack.copy();
        int initialCount = moving.getCount();
        player.getInventory().add(moving);
        inventory.setItem(slot, moving);
        inventory.setChanged();
        return moving.getCount() < initialCount;
    }

    public boolean dropInventoryItem(int slot) {
        if (slot < 0 || slot >= inventory.getContainerSize()) return false;
        ItemStack stack = inventory.removeItem(slot, inventory.getItem(slot).getCount());
        if (stack.isEmpty()) return false;
        if (!(level() instanceof ServerLevel serverLevel) || spawnAtLocation(serverLevel, stack) == null) {
            inventory.setItem(slot, stack);
            return false;
        }
        return true;
    }

    private int countWood() {
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(Items.OAK_LOG) || stack.is(Items.SPRUCE_LOG) || stack.is(Items.BIRCH_LOG) ||
                    stack.is(Items.JUNGLE_LOG) || stack.is(Items.ACACIA_LOG) || stack.is(Items.DARK_OAK_LOG) ||
                    stack.is(Items.MANGROVE_LOG) || stack.is(Items.CHERRY_LOG) || stack.is(Items.PALE_OAK_LOG)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private int countStone() {
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(Items.COBBLESTONE) || stack.is(Items.STONE)) total += stack.getCount();
        }
        return total;
    }

    private int countCustomItem() {
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.getItem().toString().toLowerCase(Locale.ROOT).contains(customItem)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    @Override
    public boolean hurtServer(ServerLevel serverLevel, DamageSource source, float amount) {
        lastDamageTick = tickCount;
        boolean damaged = super.hurtServer(serverLevel, source, amount);
        if (damaged && getHealth() <= getMaxHealth() * 0.35F) {
            stopTask();
            mode = "wait";
            Entity attacker = source.getEntity();
            if (attacker != null) {
                Vec3 away = position().subtract(attacker.position()).normalize().scale(12.0D);
                this.getNavigation().moveTo(position().x + away.x, position().y, position().z + away.z, 1.25D);
            }
        }
        return damaged;
    }

    @Override
    public void die(DamageSource damageSource) {
        if (level() instanceof ServerLevel serverLevel && !deathPolicy.equals("keep")) {
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.removeItemNoUpdate(i);
                if (!stack.isEmpty()) spawnAtLocation(serverLevel, stack);
            }
        }
        if (owner != null) {
            owner.displayClientMessage(Component.literal("§cŞimdilim Bot öldü: " + blockPosition()), false);
        }
        super.die(damageSource);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) return;

        if (getHealth() < getMaxHealth() && getHunger() >= 18 &&
                tickCount - lastDamageTick >= 100 && --regenCooldown <= 0) {
            heal(1.0F);
            entityData.set(HUNGER, Math.max(0, getHunger() - 1));
            regenCooldown = 40;
        }
        if (getHealth() < getMaxHealth() * 0.35F) {
            stopTask();
            mode = "wait";
        }

        if (tickCount % 200 == 0) {
            int hunger = Math.max(0, entityData.get(HUNGER) - 1);
            entityData.set(HUNGER, hunger);
            if (hunger == 0 && tickCount % 80 == 0 && level() instanceof ServerLevel serverLevel) {
                hurtServer(serverLevel, damageSources().starve(), 1.0F);
            }
        } else if (entityData.get(HUNGER) == 0 && tickCount % 80 == 0 &&
                level() instanceof ServerLevel serverLevel) {
            hurtServer(serverLevel, damageSources().starve(), 1.0F);
        }

        autoEat();
        autoEquip();

        if (--actionCooldown >= 0) return;

        String command = getTask().toLowerCase(Locale.ROOT);
        if (command.isEmpty() && !mode.equals("home")) return;

        if (owner == null || owner.isRemoved()) {
            owner = ownerUuid == null
                    ? level().getNearestPlayer(this, 16.0D)
                    : level().getPlayerByUUID(ownerUuid);
        }

        if (mode.equals("follow") || command.contains("beni takip") || command.startsWith("follow")) {
            if (owner != null) this.getNavigation().moveTo(owner, 1.15D);
        } else if (mode.equals("wait")) {
            this.getNavigation().stop();
        } else if (mode.equals("home")) {
            returnHome();
        } else if (taskType.equals("home")) {
            returnHome();
        } else if (taskType.equals("wood")) {
            if (getTaskProgress() >= getTaskTarget()) completeTask();
            else {
                if (!collectNearbyItems()) chopNearbyTree();
            }
        } else if (taskType.equals("stone")) {
            if (getTaskProgress() >= getTaskTarget()) completeTask();
            else {
                if (!collectNearbyItems()) mineStone();
            }
        } else if (taskType.equals("custom")) {
            if (getTaskProgress() >= getTaskTarget()) completeTask();
            else if (!collectNearbyItems()) {
                if (customItem.contains("coal")) mineNearbyOres("kömür");
                else if (customItem.contains("diamond")) mineNearbyOres("elmas");
                else if (customItem.contains("iron")) mineNearbyOres("demir");
                else if (customItem.contains("gold")) mineNearbyOres("altın");
                else chopNearbyTree();
            }
        } else if (taskType.equals("excavate")) {
            excavateNextBlock();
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

    private void completeTask() {
        taskComplete = true;
        mode = "wait";
        task = "";
        taskType = "";
        syncState();
        getNavigation().stop();
    }

    private void returnHome() {
        if (homePosition == null) {
            homePosition = blockPosition();
            completeTask();
            return;
        }
        if (blockPosition().distSqr(homePosition) <= 4.0D) {
            completeTask();
            return;
        }
        getNavigation().moveTo(homePosition.getX() + 0.5D, homePosition.getY(), homePosition.getZ() + 0.5D, 1.1D);
    }

    private void mineStone() {
        if (!hasPickaxe()) {
            getNavigation().stop();
            return;
        }
        breakBlockNear(net.minecraft.world.level.block.Blocks.STONE);
    }

    private boolean hasPickaxe() {
        if (!pickaxeAllowed) return false;
        ItemStack hand = getMainHandItem();
        if (hand.is(Items.WOODEN_PICKAXE) || hand.is(Items.STONE_PICKAXE) || hand.is(Items.IRON_PICKAXE) ||
                hand.is(Items.GOLDEN_PICKAXE) || hand.is(Items.DIAMOND_PICKAXE) || hand.is(Items.NETHERITE_PICKAXE)) {
            return true;
        }
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(Items.WOODEN_PICKAXE) || stack.is(Items.STONE_PICKAXE) || stack.is(Items.IRON_PICKAXE) ||
                    stack.is(Items.GOLDEN_PICKAXE) || stack.is(Items.DIAMOND_PICKAXE) || stack.is(Items.NETHERITE_PICKAXE)) {
                if (getMainHandItem().isEmpty()) {
                    setItemInHand(InteractionHand.MAIN_HAND, inventory.removeItem(i, 1));
                    return true;
                }
            }
        }
        return false;
    }

    private void autoEat() {
        if (!foodAllowed) return;
        if (getHunger() >= 18 && this.getHealth() >= this.getMaxHealth() - 1.0F) return;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            FoodProperties food = stack.get(DataComponents.FOOD);
            if (stack.isEmpty() || food == null) continue;
            if (getHunger() < 18) entityData.set(HUNGER, Math.min(20, getHunger() + food.nutrition()));
            if (this.getHealth() < this.getMaxHealth() - 1.0F) this.heal(food.nutrition());
            stack.shrink(1);
            return;
        }
    }

    private void autoEquip() {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            if (swordAllowed && getMainHandItem().isEmpty() && !taskType.equals("stone") &&
                    (stack.is(Items.WOODEN_SWORD) || stack.is(Items.STONE_SWORD) || stack.is(Items.IRON_SWORD) ||
                    stack.is(Items.GOLDEN_SWORD) || stack.is(Items.DIAMOND_SWORD) || stack.is(Items.NETHERITE_SWORD))) {
                setItemInHand(InteractionHand.MAIN_HAND, inventory.removeItem(i, 1));
            }
            if (pickaxeAllowed && getMainHandItem().isEmpty() && taskType.equals("stone") &&
                    (stack.is(Items.WOODEN_PICKAXE) || stack.is(Items.STONE_PICKAXE) ||
                    stack.is(Items.IRON_PICKAXE) || stack.is(Items.GOLDEN_PICKAXE) ||
                    stack.is(Items.DIAMOND_PICKAXE) || stack.is(Items.NETHERITE_PICKAXE))) {
                setItemInHand(InteractionHand.MAIN_HAND, inventory.removeItem(i, 1));
            }
            if (axeAllowed && getMainHandItem().isEmpty() && taskType.equals("wood") &&
                    (stack.is(Items.WOODEN_AXE) || stack.is(Items.STONE_AXE) ||
                    stack.is(Items.IRON_AXE) || stack.is(Items.GOLDEN_AXE) ||
                    stack.is(Items.DIAMOND_AXE) || stack.is(Items.NETHERITE_AXE))) {
                setItemInHand(InteractionHand.MAIN_HAND, inventory.removeItem(i, 1));
            }
            if (shieldAllowed && getItemBySlot(EquipmentSlot.OFFHAND).isEmpty() && stack.is(Items.SHIELD))
                setItemSlot(EquipmentSlot.OFFHAND, inventory.removeItem(i, 1));
            if (helmetAllowed && getItemBySlot(EquipmentSlot.HEAD).isEmpty() &&
                    (stack.is(Items.DIAMOND_HELMET) || stack.is(Items.IRON_HELMET) || stack.is(Items.NETHERITE_HELMET)))
                setItemSlot(EquipmentSlot.HEAD, inventory.removeItem(i, 1));
            if (chestAllowed && getItemBySlot(EquipmentSlot.CHEST).isEmpty() &&
                    (stack.is(Items.DIAMOND_CHESTPLATE) || stack.is(Items.IRON_CHESTPLATE) || stack.is(Items.NETHERITE_CHESTPLATE)))
                setItemSlot(EquipmentSlot.CHEST, inventory.removeItem(i, 1));
            if (leggingsAllowed && getItemBySlot(EquipmentSlot.LEGS).isEmpty() &&
                    (stack.is(Items.DIAMOND_LEGGINGS) || stack.is(Items.IRON_LEGGINGS) || stack.is(Items.NETHERITE_LEGGINGS)))
                setItemSlot(EquipmentSlot.LEGS, inventory.removeItem(i, 1));
            if (bootsAllowed && getItemBySlot(EquipmentSlot.FEET).isEmpty() &&
                    (stack.is(Items.DIAMOND_BOOTS) || stack.is(Items.IRON_BOOTS) || stack.is(Items.NETHERITE_BOOTS)))
                setItemSlot(EquipmentSlot.FEET, inventory.removeItem(i, 1));
        }
    }

    private boolean collectNearbyItems() {
        var nearby = level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        this.getBoundingBox().inflate(12.0D), item -> item.isAlive())
                .stream().min((a, b) -> Double.compare(distanceToSqr(a), distanceToSqr(b)));
        if (nearby.isEmpty()) return false;

        var item = nearby.get();
        this.getNavigation().moveTo(item, 1.15D);
        if (this.distanceToSqr(item) >= 3.0D) return true;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack current = inventory.getItem(i);
            if (current.isEmpty()) {
                inventory.setItem(i, item.getItem().copy());
                item.discard();
                return true;
            }
            if (ItemStack.isSameItemSameComponents(current, item.getItem()) &&
                    current.getCount() < current.getMaxStackSize()) {
                int moved = Math.min(item.getItem().getCount(), current.getMaxStackSize() - current.getCount());
                current.grow(moved);
                item.getItem().shrink(moved);
                if (item.getItem().isEmpty()) item.discard();
                return true;
            }
        }
        return true;
    }

    private void attackNearestHostile() {
        level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(18.0D),
                entity -> entity != this && entity instanceof Monster && entity.isAlive())
                .stream().min((a, b) -> Double.compare(distanceToSqr(a), distanceToSqr(b)))
                .ifPresent(target -> {
                    this.getNavigation().moveTo(target, 1.25D);
                    if (distanceToSqr(target) < 5.0D && level() instanceof ServerLevel serverLevel) {
                        this.doHurtTarget(serverLevel, target);
                    }
                });
    }

    private void mineNearbyOres(String command) {
        if (!hasPickaxe()) return;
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
            if (level().getBlockState(pos).getBlock() == wanted ||
                    (wanted == net.minecraft.world.level.block.Blocks.OAK_LOG &&
                            level().getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS))) {
                found = pos.immutable();
                break;
            }
        }

        if (found == null) return;
        this.getNavigation().moveTo(found.getX() + 0.5D, found.getY(), found.getZ() + 0.5D, 1.1D);
        if (distanceToSqr(Vec3.atCenterOf(found)) < 16.0D) {
            var state = level().getBlockState(found);
            Block.dropResources(state, level(), found, level().getBlockEntity(found), this, getMainHandItem());
            level().destroyBlock(found, false, this);
        }
    }

    private void excavateNextBlock() {
        if (excavationStart == null || isInventoryFull()) {
            if (isInventoryFull()) stopTask();
            return;
        }
        int total = excavationWidth * excavationLength * excavationHeight;
        if (excavationProgress >= total) {
            completeTask();
            return;
        }
        int index = excavationProgress;
        int yOffset = index / (excavationWidth * excavationLength);
        int zOffset = (index / excavationWidth) % excavationLength;
        int xOffset = index % excavationWidth;
        BlockPos found = excavationStart.offset(xOffset, -yOffset, zOffset);
        var state = level().getBlockState(found);
        if (state.isAir() || level().getBlockEntity(found) != null
                || state.getBlock() == net.minecraft.world.level.block.Blocks.BEDROCK
                || state.getBlock() == net.minecraft.world.level.block.Blocks.LAVA
                || state.getBlock() == net.minecraft.world.level.block.Blocks.WATER) {
            excavationProgress++;
            return;
        }
        this.getNavigation().moveTo(found.getX() + 0.5D, found.getY(), found.getZ() + 0.5D, 1.1D);
        if (distanceToSqr(Vec3.atCenterOf(found)) >= 16.0D) return;
        Block.dropResources(state, level(), found, level().getBlockEntity(found), this, getMainHandItem());
        level().destroyBlock(found, false, this);
        excavationProgress++;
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
    public void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Task", getTask());
        output.putString("Mode", mode);
        output.putString("TaskType", taskType);
        output.putBoolean("TaskComplete", taskComplete);
        output.putInt("Hunger", entityData.get(HUNGER));
        output.putBoolean("HelmetAllowed", helmetAllowed);
        output.putBoolean("ChestAllowed", chestAllowed);
        output.putBoolean("LeggingsAllowed", leggingsAllowed);
        output.putBoolean("BootsAllowed", bootsAllowed);
        output.putBoolean("SwordAllowed", swordAllowed);
        output.putBoolean("PickaxeAllowed", pickaxeAllowed);
        output.putBoolean("AxeAllowed", axeAllowed);
        output.putBoolean("ShieldAllowed", shieldAllowed);
        output.putBoolean("FoodAllowed", foodAllowed);
        output.putBoolean("BestArmor", bestArmor);
        output.putBoolean("BestWeapon", bestWeapon);
        output.putBoolean("BestTools", bestTools);
        output.putString("DeathPolicy", deathPolicy);
        output.putInt("CustomTarget", customTarget);
        output.putString("CustomItem", customItem);
        output.putInt("TaskPriority", taskPriority);
        output.putInt("ExcavationWidth", excavationWidth);
        output.putInt("ExcavationLength", excavationLength);
        output.putInt("ExcavationHeight", excavationHeight);
        output.putInt("ExcavationProgress", excavationProgress);
        if (excavationStart != null) {
            output.putInt("ExcavationX", excavationStart.getX());
            output.putInt("ExcavationY", excavationStart.getY());
            output.putInt("ExcavationZ", excavationStart.getZ());
        }
        if (ownerUuid != null) output.putString("Owner", ownerUuid.toString());
        if (homePosition != null) {
            output.putInt("HomeX", homePosition.getX());
            output.putInt("HomeY", homePosition.getY());
            output.putInt("HomeZ", homePosition.getZ());
        }
        ContainerHelper.saveAllItems(output, inventory.getItems());
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setTask(input.getString("Task").orElse(""));
        mode = input.getString("Mode").orElse("wait");
        taskType = input.getString("TaskType").orElse("");
        taskComplete = input.getBooleanOr("TaskComplete", false);
        entityData.set(HUNGER, Math.max(0, Math.min(20, input.getInt("Hunger").orElse(20))));
        helmetAllowed = input.getBooleanOr("HelmetAllowed", true);
        chestAllowed = input.getBooleanOr("ChestAllowed", true);
        leggingsAllowed = input.getBooleanOr("LeggingsAllowed", true);
        bootsAllowed = input.getBooleanOr("BootsAllowed", true);
        swordAllowed = input.getBooleanOr("SwordAllowed", true);
        pickaxeAllowed = input.getBooleanOr("PickaxeAllowed", true);
        axeAllowed = input.getBooleanOr("AxeAllowed", true);
        shieldAllowed = input.getBooleanOr("ShieldAllowed", true);
        foodAllowed = input.getBooleanOr("FoodAllowed", true);
        bestArmor = input.getBooleanOr("BestArmor", true);
        bestWeapon = input.getBooleanOr("BestWeapon", true);
        bestTools = input.getBooleanOr("BestTools", true);
        deathPolicy = input.getString("DeathPolicy").orElse("drop");
        customTarget = input.getInt("CustomTarget").orElse(32);
        customItem = input.getString("CustomItem").orElse("oak_log");
        taskPriority = input.getInt("TaskPriority").orElse(0);
        excavationWidth = input.getInt("ExcavationWidth").orElse(4);
        excavationLength = input.getInt("ExcavationLength").orElse(4);
        excavationHeight = input.getInt("ExcavationHeight").orElse(4);
        excavationProgress = input.getInt("ExcavationProgress").orElse(0);
        var excavX = input.getInt("ExcavationX");
        var excavY = input.getInt("ExcavationY");
        var excavZ = input.getInt("ExcavationZ");
        if (excavX.isPresent() && excavY.isPresent() && excavZ.isPresent()) {
            excavationStart = new BlockPos(excavX.get(), excavY.get(), excavZ.get());
        }
        input.getString("Owner").ifPresent(owner -> {
            try {
                ownerUuid = UUID.fromString(owner);
            } catch (IllegalArgumentException exception) {
                LOGGER.warn("Ignoring invalid owner UUID on bot {}", getId());
            }
        });
        var homeX = input.getInt("HomeX");
        var homeY = input.getInt("HomeY");
        var homeZ = input.getInt("HomeZ");
        if (homeX.isPresent() && homeY.isPresent() && homeZ.isPresent()) {
            homePosition = new BlockPos(homeX.get(), homeY.get(), homeZ.get());
        }
        ContainerHelper.loadAllItems(input, inventory.getItems());
        syncState();
    }
}
