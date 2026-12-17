package com.simdilim.bot;

import com.simdilim.bot.entity.BotEntity;
import com.simdilim.bot.menu.BotMenu;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import org.slf4j.Logger;

@Mod(SimdilimBot.MOD_ID)
public class SimdilimBot {
    public static final String MOD_ID = "simdilim_bot";
    private static final Logger LOGGER = LogUtils.getLogger();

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
                    .build(ResourceKey.create(Registries.ENTITY_TYPE,
                            ResourceLocation.fromNamespaceAndPath(MOD_ID, "bot"))));

    public static final RegistryObject<Item> BOT_SPAWN_EGG = ITEMS.register("bot_spawn_egg",
            () -> new SpawnEggItem(new Item.Properties()
                    .setId(ITEMS.key("bot_spawn_egg"))
                    .spawnEgg(BOT.get())));

    public static final RegistryObject<MenuType<BotMenu>> BOT_MENU =
            MENUS.register("bot_menu", () -> IForgeMenuType.create(BotMenu::new));

    public SimdilimBot(FMLJavaModLoadingContext context) {
        BusGroup modBusGroup = context.getModBusGroup();
        ENTITIES.register(modBusGroup);
        ITEMS.register(modBusGroup);
        MENUS.register(modBusGroup);
        FMLCommonSetupEvent.getBus(modBusGroup).addListener(this::commonSetup);
        EntityAttributeCreationEvent.BUS.addListener(this::attributes);
        BuildCreativeModeTabContentsEvent.BUS.addListener(this::creativeTab);
        RegisterCommandsEvent.BUS.addListener(com.simdilim.bot.command.BotCommands::register);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("Simdilim Bot initialized");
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
