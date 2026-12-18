package com.simdilim.bot.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.simdilim.bot.entity.BotEntity;
import com.simdilim.bot.menu.BotMenu;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.RegisterCommandsEvent;

public final class BotCommands {
    private BotCommands() {}

    public static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("bot");

        root.then(Commands.literal("control")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .then(Commands.argument("action", StringArgumentType.word())
                                .executes(ctx -> {
                                    BotEntity bot = findBot(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id"));
                                    if (bot == null) return 0;
                                    ServerPlayer player = ctx.getSource().getPlayer();
                                    if (player != null) bot.setOwner(player);

                                    switch (StringArgumentType.getString(ctx, "action")) {
                                        case "follow" -> bot.setMode("follow");
                                        case "wait" -> bot.setMode("wait");
                                        case "mode" -> bot.setMode(bot.getMode().equals("follow") ? "wait" : "follow");
                                        case "stop" -> bot.stopTask();
                                        default -> {
                                            ctx.getSource().sendFailure(Component.literal("Bilinmeyen bot komutu."));
                                            return 0;
                                        }
                                    }
                                    return 1;
                                }))));

        root.then(Commands.literal("task")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .then(Commands.argument("task", StringArgumentType.word())
                                .executes(ctx -> {
                                    BotEntity bot = findBot(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id"));
                                    if (bot == null) return 0;
                                    String task = StringArgumentType.getString(ctx, "task");
                                    if (!task.equals("wood") && !task.equals("stone") && !task.equals("home")) {
                                        ctx.getSource().sendFailure(Component.literal("Görev wood, stone veya home olmalı."));
                                        return 0;
                                    }
                                    ServerPlayer player = ctx.getSource().getPlayer();
                                    if (player != null) bot.setOwner(player);
                                    bot.startTask(task);
                                    return 1;
                                }))));

        root.then(Commands.literal("taskcustom")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .then(Commands.argument("item", StringArgumentType.word())
                                .then(Commands.argument("target", IntegerArgumentType.integer(1, 100000))
                                        .then(Commands.argument("priority", IntegerArgumentType.integer(0, 10))
                                                .executes(ctx -> {
                                                    BotEntity bot = findBot(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id"));
                                                    if (bot == null) return 0;
                                                    bot.setCustomTask(
                                                            StringArgumentType.getString(ctx, "item"),
                                                            IntegerArgumentType.getInteger(ctx, "target"),
                                                            IntegerArgumentType.getInteger(ctx, "priority"));
                                                    return 1;
                                                }))))));

        root.then(Commands.literal("excavate")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .then(Commands.argument("width", IntegerArgumentType.integer(1, 128))
                                .then(Commands.argument("length", IntegerArgumentType.integer(1, 128))
                                        .then(Commands.argument("height", IntegerArgumentType.integer(1, 64))
                                                .executes(ctx -> {
                                                    BotEntity bot = findBot(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id"));
                                                    if (bot == null) return 0;
                                                    bot.configureExcavation(
                                                            IntegerArgumentType.getInteger(ctx, "width"),
                                                            IntegerArgumentType.getInteger(ctx, "length"),
                                                            IntegerArgumentType.getInteger(ctx, "height"));
                                                    bot.startExcavation();
                                                    return 1;
                                                }))))));

        root.then(Commands.literal("equipment")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .then(Commands.argument("setting", StringArgumentType.word())
                                .executes(ctx -> {
                                    BotEntity bot = findBot(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id"));
                                    if (bot == null) return 0;
                                    String setting = StringArgumentType.getString(ctx, "setting");
                                    bot.toggleEquipmentSetting(setting);
                                    return 1;
                                }))));

        root.then(Commands.literal("death")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .then(Commands.argument("policy", StringArgumentType.word())
                                .executes(ctx -> {
                                    BotEntity bot = findBot(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id"));
                                    if (bot == null) return 0;
                                    bot.setDeathPolicy(StringArgumentType.getString(ctx, "policy"));
                                    return 1;
                                }))));

        root.then(Commands.literal("transfer")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .then(Commands.argument("slot", IntegerArgumentType.integer(0, 26))
                                .then(Commands.argument("action", StringArgumentType.word())
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayer();
                                            if (player == null || !(player.containerMenu instanceof BotMenu menu)) {
                                                ctx.getSource().sendFailure(Component.literal("Önce bot panelini aç."));
                                                return 0;
                                            }
                                            BotEntity bot = findBot(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id"));
                                            if (bot == null || menu.getBot() != bot || player.distanceToSqr(bot) > 64.0D) {
                                                ctx.getSource().sendFailure(Component.literal("Bu bot paneli açık değil."));
                                                return 0;
                                            }
                                            int slot = IntegerArgumentType.getInteger(ctx, "slot");
                                            boolean success = switch (StringArgumentType.getString(ctx, "action")) {
                                                case "take" -> bot.transferToPlayer(player, slot);
                                                case "drop" -> bot.dropInventoryItem(slot);
                                                default -> false;
                                            };
                                            if (!success) {
                                                ctx.getSource().sendFailure(Component.literal("Eşya aktarılamadı; envanter dolu veya yuva boş."));
                                                return 0;
                                            }
                                            return 1;
                                        })))));

        root.then(Commands.literal("command")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    BotEntity bot = findBot(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id"));
                                    if (bot == null) return 0;
                                    bot.setTask(StringArgumentType.getString(ctx, "text"));
                                    ServerPlayer player = ctx.getSource().getPlayer();
                                    if (player != null) bot.setOwner(player);
                                    return 1;
                                }))));

        root.then(Commands.literal("stop")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .executes(ctx -> {
                            BotEntity bot = findBot(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "id"));
                            if (bot == null) return 0;
                            bot.stopTask();
                            return 1;
                        })));

        event.getDispatcher().register(root);
    }

    private static BotEntity findBot(CommandSourceStack source, int id) {
        Entity entity = source.getLevel().getEntity(id);
        if (entity instanceof BotEntity bot) {
            ServerPlayer player = source.getPlayer();
            if (player != null && player.distanceToSqr(bot) > 64.0D) {
                source.sendFailure(Component.literal("Botun yanında olmalısın."));
                return null;
            }
            if (player != null && !bot.claimOrIsOwner(player)) {
                source.sendFailure(Component.literal("Bu bot başka bir oyuncuya ait."));
                return null;
            }
            return bot;
        }
        source.sendFailure(Component.literal("Bot bulunamadı."));
        return null;
    }
}
