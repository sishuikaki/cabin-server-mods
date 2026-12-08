package dev.cabin.tunnel;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class TunnelCommand {
    private TunnelCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.m_82127_("tunnel")
                .executes(ctx -> showStatus(ctx.getSource()))
                .then(Commands.m_82127_("on").executes(ctx -> setEnabled(ctx.getSource(), true)))
                .then(Commands.m_82127_("off").executes(ctx -> setEnabled(ctx.getSource(), false)))
                .then(Commands.m_82127_("reset").executes(ctx -> resetConfig(ctx.getSource())))
                .then(
                    Commands.m_82127_("mode")
                        .then(Commands.m_82127_("auto").executes(ctx -> setMode(ctx.getSource(), "auto")))
                        .then(Commands.m_82127_("straight").executes(ctx -> setMode(ctx.getSource(), "straight")))
                        .then(Commands.m_82127_("down").executes(ctx -> setMode(ctx.getSource(), "down")))
                        .then(Commands.m_82127_("up").executes(ctx -> setMode(ctx.getSource(), "up")))
                )
                .then(
                    Commands.m_82127_("trigger")
                        .then(Commands.m_82127_("shift").executes(ctx -> setTrigger(ctx.getSource(), "shift")))
                        .then(Commands.m_82127_("noshift").executes(ctx -> setTrigger(ctx.getSource(), "noshift")))
                        .then(Commands.m_82127_("always").executes(ctx -> setTrigger(ctx.getSource(), "always")))
                )
                .then(
                    Commands.m_82129_("width", IntegerArgumentType.integer(1, TunnelConfigManager.MAX_DIMENSION))
                        .then(
                            Commands.m_82129_("height", IntegerArgumentType.integer(1, TunnelConfigManager.MAX_DIMENSION))
                                .executes(ctx -> setSize(
                                    ctx.getSource(),
                                    IntegerArgumentType.getInteger(ctx, "width"),
                                    IntegerArgumentType.getInteger(ctx, "height"),
                                    null
                                ))
                                .then(
                                    Commands.m_82129_("depth", IntegerArgumentType.integer(1, TunnelConfigManager.MAX_DEPTH))
                                        .executes(ctx -> setSize(
                                            ctx.getSource(),
                                            IntegerArgumentType.getInteger(ctx, "width"),
                                            IntegerArgumentType.getInteger(ctx, "height"),
                                            IntegerArgumentType.getInteger(ctx, "depth")
                                        ))
                                )
                        )
                )
        );
    }

    private static ServerPlayer requirePlayer(CommandSourceStack source) {
        ServerPlayer player = source.m_230896_();
        if (player == null) {
            source.m_81352_(Component.m_237113_("控制台请提示玩家在游戏内使用 /tunnel（默认: 开启, Shift+镐, 3x3x3 auto 视角自动）"));
            return null;
        }
        return player;
    }

    private static int showStatus(CommandSourceStack source) {
        ServerPlayer player = source.m_230896_();
        if (player == null) {
            source.m_288197_(
                () -> Component.m_237113_("[隧道] 个人命令，玩家游戏内默认: 开启 | 按住Shift+镐触发 | 3x3x3 视角自动(auto)"),
                false
            );
            return 1;
        }
        TunnelConfigManager.PlayerConfig cfg = TunnelConfigManager.get(player.m_20148_());
        String stateText = cfg.enabled ? "开启" : "关闭";
        source.m_288197_(
            () -> Component.m_237113_(
                "[隧道] 状态: " + stateText
                    + " | 尺寸: " + cfg.width + "x" + cfg.height + "x" + cfg.depth
                    + " | 模式: " + cfg.modeLabel()
                    + " | 触发: " + cfg.triggerLabel()
            ).m_130940_(cfg.enabled ? ChatFormatting.AQUA : ChatFormatting.GRAY),
            false
        );
        source.m_288197_(
            () -> Component.m_237113_(
                "用法: /tunnel <宽> <高> [深] | /tunnel mode <auto|straight|down|up> | /tunnel trigger <shift|noshift|always> | /tunnel <on|off|reset>"
            ).m_130940_(ChatFormatting.DARK_GRAY),
            false
        );
        return 1;
    }

    private static int setEnabled(CommandSourceStack source, boolean enabled) {
        ServerPlayer player = requirePlayer(source);
        if (player == null) {
            return 0;
        }
        TunnelConfigManager.PlayerConfig cfg = TunnelConfigManager.update(player.m_20148_(), c -> c.enabled = enabled);
        source.m_288197_(
            () -> Component.m_237113_(
                enabled
                    ? "[隧道] 已开启持续隧道掘进（" + cfg.triggerLabel() + "，" + cfg.width + "x" + cfg.height + "x" + cfg.depth + "，" + cfg.modeLabel() + "）"
                    : "[隧道] 已关闭隧道掘进（普通镐挖恢复单格）"
            ).m_130940_(enabled ? ChatFormatting.GREEN : ChatFormatting.YELLOW),
            false
        );
        return 1;
    }

    private static int setMode(CommandSourceStack source, String mode) {
        ServerPlayer player = requirePlayer(source);
        if (player == null) {
            return 0;
        }
        TunnelConfigManager.PlayerConfig cfg = TunnelConfigManager.update(player.m_20148_(), c -> {
            c.enabled = true;
            c.mode = mode;
        });
        source.m_288197_(
            () -> Component.m_237113_("[隧道] 模式已切换为: " + cfg.modeLabel() + "（" + cfg.width + "x" + cfg.height + "x" + cfg.depth + "）")
                .m_130940_(ChatFormatting.AQUA),
            false
        );
        return 1;
    }

    private static int setTrigger(CommandSourceStack source, String trigger) {
        ServerPlayer player = requirePlayer(source);
        if (player == null) {
            return 0;
        }
        TunnelConfigManager.PlayerConfig cfg = TunnelConfigManager.update(player.m_20148_(), c -> {
            c.enabled = true;
            c.trigger = trigger;
        });
        source.m_288197_(
            () -> Component.m_237113_("[隧道] 触发方式已设为: " + cfg.triggerLabel())
                .m_130940_(ChatFormatting.AQUA),
            false
        );
        return 1;
    }

    private static int setSize(CommandSourceStack source, int width, int height, Integer depth) {
        ServerPlayer player = requirePlayer(source);
        if (player == null) {
            return 0;
        }
        TunnelConfigManager.PlayerConfig cfg = TunnelConfigManager.update(player.m_20148_(), c -> {
            c.enabled = true;
            c.width = width;
            c.height = height;
            if (depth != null) {
                c.depth = depth;
            }
        });
        source.m_288197_(
            () -> Component.m_237113_(
                "[隧道] 尺寸已设为 " + cfg.width + "x" + cfg.height + "x" + cfg.depth + "（单次最多破坏 100 格，" + cfg.modeLabel() + "）"
            ).m_130940_(ChatFormatting.AQUA),
            false
        );
        return 1;
    }

    private static int resetConfig(CommandSourceStack source) {
        ServerPlayer player = requirePlayer(source);
        if (player == null) {
            return 0;
        }
        TunnelConfigManager.PlayerConfig cfg = TunnelConfigManager.reset(player.m_20148_());
        source.m_288197_(
            () -> Component.m_237113_(
                "[隧道] 已重置默认配置: 开启 | " + cfg.width + "x" + cfg.height + "x" + cfg.depth + " | " + cfg.modeLabel() + " | " + cfg.triggerLabel()
            ).m_130940_(ChatFormatting.GREEN),
            false
        );
        return 1;
    }
}
