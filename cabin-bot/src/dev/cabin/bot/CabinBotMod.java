package dev.cabin.bot;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;

@Mod("cabin_bot")
public class CabinBotMod {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_bot");
    private static final SuggestionProvider<CommandSourceStack> BOT_NAME_SUGGESTIONS =
        (ctx, builder) -> SharedSuggestionProvider.m_82981_(
            BotManager.listStatuses().stream().map(s -> s.entry.name),
            builder
        );

    public CabinBotMod() {
        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("CABIN Server Bot v1.0.2 loaded (pure server-side invulnerable AFK bot via /bot)");
    }

    @SubscribeEvent
    public void onServerAboutToStart(ServerAboutToStartEvent event) {
        BotManager.resetAndLoad(event.getServer());
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        BotManager.onServerStarted(event.getServer());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        BotManager.onServerStopping(event.getServer());
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && !(sp instanceof FakePlayer)) {
            MinecraftServer server = sp.m_20194_();
            if (server != null) {
                BotManager.onRealPlayerLoggedIn(server, sp);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && !(sp instanceof FakePlayer)) {
            MinecraftServer server = sp.m_20194_();
            if (server != null) {
                BotManager.onRealPlayerLoggedOut(server, sp);
            }
        }
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
            Commands.m_82127_("bot")
                .requires(CabinBotMod::canUseBotCommand)
                .executes(ctx -> listBots(ctx.getSource()))
                .then(Commands.m_82127_("list").executes(ctx -> listBots(ctx.getSource())))
                .then(
                    Commands.m_82127_("spawn")
                        .then(
                            Commands.m_82129_("name", StringArgumentType.word())
                                .executes(ctx -> spawnAtSelf(
                                    ctx.getSource(),
                                    StringArgumentType.getString(ctx, "name")
                                ))
                                .then(
                                    Commands.m_82129_("dimension", DimensionArgument.m_88805_())
                                        .then(
                                            Commands.m_82129_("pos", Vec3Argument.m_120841_())
                                                .executes(ctx -> spawnAtExplicit(
                                                    ctx.getSource(),
                                                    StringArgumentType.getString(ctx, "name"),
                                                    DimensionArgument.m_88808_(ctx, "dimension"),
                                                    Vec3Argument.m_120844_(ctx, "pos")
                                                ))
                                        )
                                )
                        )
                )
                .then(
                    Commands.m_82127_("tp")
                        .then(
                            Commands.m_82129_("name", StringArgumentType.word())
                                .suggests(BOT_NAME_SUGGESTIONS)
                                .executes(ctx -> tpBotToSelf(
                                    ctx.getSource(),
                                    StringArgumentType.getString(ctx, "name")
                                ))
                        )
                )
                .then(
                    Commands.m_82127_("remove")
                        .then(
                            Commands.m_82129_("name", StringArgumentType.word())
                                .suggests(BOT_NAME_SUGGESTIONS)
                                .executes(ctx -> removeBot(
                                    ctx.getSource(),
                                    StringArgumentType.getString(ctx, "name")
                                ))
                        )
                )
                .then(
                    Commands.m_82127_("despawn")
                        .then(
                            Commands.m_82129_("name", StringArgumentType.word())
                                .suggests(BOT_NAME_SUGGESTIONS)
                                .executes(ctx -> removeBot(
                                    ctx.getSource(),
                                    StringArgumentType.getString(ctx, "name")
                                ))
                        )
                )
                .then(
                    Commands.m_82127_("kill")
                        .then(
                            Commands.m_82129_("name", StringArgumentType.word())
                                .suggests(BOT_NAME_SUGGESTIONS)
                                .executes(ctx -> removeBot(
                                    ctx.getSource(),
                                    StringArgumentType.getString(ctx, "name")
                                ))
                        )
                )
                .then(Commands.m_82127_("clear").executes(ctx -> clearBots(ctx.getSource())))
                .then(
                    Commands.m_82127_("offline")
                        .executes(ctx -> showOfflineMode(ctx.getSource()))
                        .then(Commands.m_82127_("on").executes(ctx -> setOfflineMode(ctx.getSource(), true)))
                        .then(Commands.m_82127_("off").executes(ctx -> setOfflineMode(ctx.getSource(), false)))
                )
        );
    }

    private static boolean canUseBotCommand(CommandSourceStack source) {
        if (source.m_6761_(2)) {
            return true;
        }
        ServerPlayer player = source.m_230896_();
        return player != null && !(player instanceof FakePlayer);
    }

    private static int spawnAtSelf(CommandSourceStack source, String name) {
        ServerPlayer player = source.m_230896_();
        if (player == null) {
            source.m_81352_(Component.m_237113_("控制台请使用: /bot spawn <name> <dimension> <x> <y> <z>"));
            return 0;
        }
        return doSpawn(
            source,
            name,
            (ServerLevel) player.m_9236_(),
            player.m_20185_(),
            player.m_20186_(),
            player.m_20189_(),
            player.m_146908_(),
            player.m_146909_()
        );
    }

    private static int spawnAtExplicit(
            CommandSourceStack source,
            String name,
            ServerLevel level,
            Vec3 pos) {
        return doSpawn(source, name, level, pos.f_82479_, pos.f_82480_, pos.f_82481_, 0.0f, 0.0f);
    }

    private static int doSpawn(
            CommandSourceStack source,
            String name,
            ServerLevel level,
            double x,
            double y,
            double z,
            float yaw,
            float pitch) {
        BotManager.SpawnOutcome outcome = BotManager.spawnOrMove(
            source.m_81377_(), name, level, x, y, z, yaw, pitch
        );
        String dimId = level.m_46472_().m_135782_().toString();
        String coord = String.format(Locale.ROOT, "%.1f, %.1f, %.1f", x, y, z);
        switch (outcome) {
            case INVALID_NAME -> {
                source.m_81352_(Component.m_237113_("[Bot] 名称只允许 1~16 位字母、数字、_ 或 -"));
                return 0;
            }
            case LIMIT_REACHED -> {
                source.m_81352_(Component.m_237113_(
                    "[Bot] 已达全服上限 (" + BotManager.MAX_BOTS + " 个)，请先 /bot remove <name> 或 /bot tp <name>"
                ));
                return 0;
            }
            case SAVED_PAUSED -> {
                source.m_288197_(
                    () -> Component.m_237113_(
                        "[Bot] 已保存假人 " + name + " @ " + dimId + " (" + coord
                            + ")，当前无人在线且 offline=off 暂未激活（执行 /bot offline on 或玩家上线后自动激活）"
                    ).m_130940_(ChatFormatting.YELLOW),
                    false
                );
                return 1;
            }
            case MOVED -> {
                source.m_288197_(
                    () -> Component.m_237113_(
                        "[Bot] 已将假人 " + name + " 移动到 " + dimId + " (" + coord + ")（无敌 + 不引怪 + 5x5 区块/支持刷怪塔）"
                    ).m_130940_(ChatFormatting.GREEN),
                    false
                );
                return 1;
            }
            case SPAWNED -> {
                source.m_288197_(
                    () -> Component.m_237113_(
                        "[Bot] 已召唤假人 " + name + " @ " + dimId + " (" + coord + ")（无敌 + 不引怪 + 5x5 区块/支持刷怪塔）"
                    ).m_130940_(ChatFormatting.GREEN),
                    false
                );
                return 1;
            }
        }
        return 1;
    }

    private static int tpBotToSelf(CommandSourceStack source, String name) {
        ServerPlayer player = source.m_230896_();
        if (player == null) {
            source.m_81352_(Component.m_237113_("请在游戏内执行 /bot tp <name>，或用 /bot spawn <name> <dimension> <x> <y> <z>"));
            return 0;
        }
        boolean ok = BotManager.moveExisting(
            source.m_81377_(),
            name,
            (ServerLevel) player.m_9236_(),
            player.m_20185_(),
            player.m_20186_(),
            player.m_20189_(),
            player.m_146908_(),
            player.m_146909_()
        );
        if (!ok) {
            source.m_81352_(Component.m_237113_("[Bot] 未找到名为 " + name + " 的假人，请先 /bot spawn " + name));
            return 0;
        }
        String dimId = ((ServerLevel) player.m_9236_()).m_46472_().m_135782_().toString();
        String coord = String.format(Locale.ROOT, "%.1f, %.1f, %.1f",
            player.m_20185_(), player.m_20186_(), player.m_20189_());
        source.m_288197_(
            () -> Component.m_237113_("[Bot] 已将假人 " + name + " 传送到你当前位置: " + dimId + " (" + coord + ")")
                .m_130940_(ChatFormatting.GREEN),
            false
        );
        return 1;
    }

    private static int removeBot(CommandSourceStack source, String name) {
        boolean removed = BotManager.removeBot(source.m_81377_(), name);
        if (!removed) {
            source.m_81352_(Component.m_237113_("[Bot] 未找到假人: " + name));
            return 0;
        }
        source.m_288197_(
            () -> Component.m_237113_("[Bot] 已收回并删除假人 " + name + "（已释放区块加载）")
                .m_130940_(ChatFormatting.YELLOW),
            false
        );
        return 1;
    }

    private static int clearBots(CommandSourceStack source) {
        int count = BotManager.clearAll(source.m_81377_());
        source.m_288197_(
            () -> Component.m_237113_("[Bot] 已清空全部假人（共 " + count + " 个）")
                .m_130940_(ChatFormatting.YELLOW),
            false
        );
        return 1;
    }

    private static int listBots(CommandSourceStack source) {
        List<BotManager.BotStatus> statuses = BotManager.listStatuses();
        String offlineText = BotManager.isKeepOffline() ? "开启 (on)" : "关闭 (off，无人自动休眠)";
        if (statuses.isEmpty()) {
            source.m_288197_(
                () -> Component.m_237113_(
                    "[Bot] 当前无假人 (0/" + BotManager.MAX_BOTS + ") | 离线挂机: " + offlineText
                ).m_130940_(ChatFormatting.AQUA),
                false
            );
            return 1;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("[Bot] 假人列表 (").append(statuses.size()).append("/").append(BotManager.MAX_BOTS)
          .append(") | 离线挂机: ").append(offlineText);
        for (BotManager.BotStatus st : statuses) {
            BotManager.BotEntry e = st.entry;
            sb.append("\n - ").append(e.name)
              .append(" [").append(st.active ? "active" : "paused").append("] @ ")
              .append(e.dimension)
              .append(String.format(Locale.ROOT, " (%.1f, %.1f, %.1f)", e.x, e.y, e.z));
        }
        String msg = sb.toString();
        source.m_288197_(() -> Component.m_237113_(msg).m_130940_(ChatFormatting.AQUA), false);
        return 1;
    }

    private static int showOfflineMode(CommandSourceStack source) {
        boolean on = BotManager.isKeepOffline();
        source.m_288197_(
            () -> Component.m_237113_(
                "[Bot] 离线挂机当前为: " + (on ? "开启 (on，全员离线后继续运行)" : "关闭 (off，全员离线后自动休眠)")
            ).m_130940_(ChatFormatting.AQUA),
            false
        );
        return 1;
    }

    private static int setOfflineMode(CommandSourceStack source, boolean enabled) {
        BotManager.setKeepOffline(source.m_81377_(), enabled);
        Component msg = enabled
            ? Component.m_237113_("[Bot] 已开启离线挂机：全员离线后假人仍会保持激活并占用 5x5 区块")
                .m_130940_(ChatFormatting.YELLOW)
            : Component.m_237113_("[Bot] 已关闭离线挂机：全员离线后假人自动休眠释放区块，任意玩家上线自动恢复")
                .m_130940_(ChatFormatting.GREEN);
        source.m_288197_(() -> msg, false);
        return 1;
    }
}
