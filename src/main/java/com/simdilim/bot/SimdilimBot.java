package com.simdilim.bot;

import com.simdilim.bot.entity.BotEntity;
import com.simdilim.bot.menu.BotMenu;
import com.simdilim.bot.network.BotNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;

@Mod(SimdilimBot.MOD_ID)
public class SimdilimBot {
    public static final String MOD_ID = "simdilim_bot";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, MOD_ID);

    public static final RegistryObject<EntityType<BotEntity>> BOT = ENTITIES.register("bot",
            () -> EntityType.Builder.of(BotEntity::new, MobCategory.CREATURE)
                    .sized(0.65f, 1.95f)
                    .clientTrackingRange(10)
                    .build("bot"));

    public static final RegistryObject<Item> BOT_SPAWN_EGG = ITEMS.register("bot_spawn_egg",
            () -> new SpawnEggItem(BOT.get(), 0x39A7E8, 0xD9F4FF, new Item.Properties()));

    public static final RegistryObject<MenuType<BotMenu>> BOT_MENU =
            MENUS.register("bot_menu", () -> IForgeMenuType.create(BotMenu::new));

    public SimdilimBot() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);

        modBus.addListener(this::commonSetup);
        modBus.addListener(this::attributes);
        modBus.addListener(this::creativeTab);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(BotNetwork::register);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(BOT.get(), BotEntity.createAttributes().build());
    }

    private void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().getNamespace().equals("minecraft")) {
            event.accept(BOT_SPAWN_EGG);
        }
    }
}
