package com.simdilim.bot.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.simdilim.bot.entity.BotEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber
public class BotCommands {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("bot");

        root.then(Commands.literal("command")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    int id = IntegerArgumentType.getInteger(ctx, "id");
                                    Entity target = ctx.getSource().getLevel().getEntity(id);
                                    String text = StringArgumentType.getString(ctx, "text");
                                    if (!(target instanceof BotEntity bot)) {
                                        ctx.getSource().sendFailure(Component.literal("Bu bir Şimdilim Bot değil."));
                                        return 0;
                                    }
                                    bot.setTask(text);
                                    ctx.getSource().sendSuccess(() -> Component.literal("Bot görevi: " + text), true);
                                    return 1;
                                }))));

        root.then(Commands.literal("stop")
                .then(Commands.argument("id", IntegerArgumentType.integer(1))
                        .executes(ctx -> {
                            int id = IntegerArgumentType.getInteger(ctx, "id");
                            Entity target = ctx.getSource().getLevel().getEntity(id);
                            if (target instanceof BotEntity bot) {
                                bot.stopTask();
                                ctx.getSource().sendSuccess(() -> Component.literal("Bot durduruldu."), true);
                                return 1;
                            }
                            ctx.getSource().sendFailure(Component.literal("Bot bulunamadı."));
                            return 0;
                        })));

        event.getDispatcher().register(root);
    }
}
