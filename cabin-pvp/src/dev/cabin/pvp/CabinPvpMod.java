package dev.cabin.pvp;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

@Mod("cabin_pvp")
public class CabinPvpMod {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_pvp");

    public CabinPvpMod() {
        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("CABIN Per-Player PvP Toggle loaded (default OFF, mutual opt-in via /pvp)");
    }

    @SubscribeEvent
    public void onServerAboutToStart(ServerAboutToStartEvent event) {
        PvpManager.load(event.getServer());
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            if (PvpManager.isEnabled(player.m_20148_())) {
                player.m_213846_(
                    Component.m_237113_("[PVP] 你的 PVP 当前为开启状态，输入 /pvp off 可随时关闭")
                        .m_130940_(ChatFormatting.YELLOW)
                );
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttackEntity(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer attacker
                && !(attacker instanceof FakePlayer)
                && event.getTarget() instanceof ServerPlayer victim
                && !(victim instanceof FakePlayer)
                && !attacker.m_20148_().equals(victim.m_20148_())
                && !PvpManager.canPvp(attacker, victim)) {
            event.setCanceled(true);
            PvpManager.notifyBlocked(attacker, victim);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer victim && !(victim instanceof FakePlayer)) {
            ServerPlayer attacker = PvpManager.resolveAttacker(event.getSource());
            if (attacker != null
                    && !attacker.m_20148_().equals(victim.m_20148_())
                    && !PvpManager.canPvp(attacker, victim)) {
                event.setCanceled(true);
                PvpManager.notifyBlocked(attacker, victim);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer victim && !(victim instanceof FakePlayer)) {
            ServerPlayer attacker = PvpManager.resolveAttacker(event.getSource());
            if (attacker != null
                    && !attacker.m_20148_().equals(victim.m_20148_())
                    && !PvpManager.canPvp(attacker, victim)) {
                event.setAmount(0.0f);
                event.setCanceled(true);
                PvpManager.notifyBlocked(attacker, victim);
            }
        }
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
            Commands.m_82127_("pvp")
                .executes(ctx -> toggleSelf(ctx.getSource()))
                .then(Commands.m_82127_("on").executes(ctx -> setSelf(ctx.getSource(), true)))
                .then(Commands.m_82127_("off").executes(ctx -> setSelf(ctx.getSource(), false)))
                .then(Commands.m_82127_("status").executes(ctx -> showStatus(ctx.getSource())))
                .then(
                    Commands.m_82127_("set")
                        .requires(src -> src.m_6761_(2))
                        .then(
                            Commands.m_82129_("player", EntityArgument.m_91466_())
                                .then(
                                    Commands.m_82127_("on").executes(ctx ->
                                        setTarget(ctx.getSource(), EntityArgument.m_91474_(ctx, "player"), true)
                                    )
                                )
                                .then(
                                    Commands.m_82127_("off").executes(ctx ->
                                        setTarget(ctx.getSource(), EntityArgument.m_91474_(ctx, "player"), false)
                                    )
                                )
                        )
                )
        );
    }

    private static int toggleSelf(CommandSourceStack source) {
        ServerPlayer player = source.m_230896_();
        if (player == null) {
            source.m_288197_(
                () -> Component.m_237113_("用法: /pvp status 或 /pvp set <player> <on|off>"),
                false
            );
            return 1;
        }
        boolean enabled = PvpManager.toggle(player.m_20148_());
        sendSelfStateMessage(source, enabled);
        return 1;
    }

    private static int setSelf(CommandSourceStack source, boolean enabled) {
        ServerPlayer player = source.m_230896_();
        if (player == null) {
            source.m_81352_(Component.m_237113_("控制台请使用 /pvp set <player> <on|off>"));
            return 0;
        }
        PvpManager.setEnabled(player.m_20148_(), enabled);
        sendSelfStateMessage(source, enabled);
        return 1;
    }

    private static void sendSelfStateMessage(CommandSourceStack source, boolean enabled) {
        Component msg = enabled
            ? Component.m_237113_("[PVP] 已开启你的 PVP（仅对同样开启 PVP 的玩家生效，输入 /pvp off 关闭）")
                .m_130940_(ChatFormatting.YELLOW)
            : Component.m_237113_("[PVP] 已关闭你的 PVP（你现在不会与其他玩家互相造成伤害）")
                .m_130940_(ChatFormatting.GREEN);
        source.m_288197_(() -> msg, false);
    }

    private static int showStatus(CommandSourceStack source) {
        ServerPlayer self = source.m_230896_();
        if (self != null) {
            boolean selfOn = PvpManager.isEnabled(self.m_20148_());
            source.m_288197_(
                () -> Component.m_237113_("[PVP] 你的状态: " + (selfOn ? "开启 (ON)" : "关闭 (OFF)"))
                    .m_130940_(selfOn ? ChatFormatting.YELLOW : ChatFormatting.GREEN),
                false
            );
        }
        MinecraftServer server = source.m_81377_();
        List<String> onlineOn = new ArrayList<>();
        for (ServerPlayer sp : server.m_6846_().m_11314_()) {
            if (!(sp instanceof FakePlayer) && PvpManager.isEnabled(sp.m_20148_())) {
                onlineOn.add(sp.m_6302_());
            }
        }
        String onlineList = onlineOn.isEmpty() ? "无" : String.join(", ", onlineOn);
        int totalSaved = PvpManager.enabledCount();
        source.m_288197_(
            () -> Component.m_237113_(
                "[PVP] 在线开启 PVP 玩家: " + onlineList + "（已持久化开启总人数: " + totalSaved + "）"
            ).m_130940_(ChatFormatting.AQUA),
            false
        );
        return 1;
    }

    private static int setTarget(CommandSourceStack source, ServerPlayer target, boolean enabled) {
        PvpManager.setEnabled(target.m_20148_(), enabled);
        String stateText = enabled ? "开启 (ON)" : "关闭 (OFF)";
        source.m_288197_(
            () -> Component.m_237113_("[PVP] 已将 " + target.m_6302_() + " 的 PVP 设为 " + stateText),
            true
        );
        target.m_213846_(
            Component.m_237113_("[PVP] 管理员已将你的 PVP 设为 " + stateText)
                .m_130940_(enabled ? ChatFormatting.YELLOW : ChatFormatting.GREEN)
        );
        return 1;
    }
}
