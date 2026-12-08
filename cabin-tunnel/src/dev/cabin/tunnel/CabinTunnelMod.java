package dev.cabin.tunnel;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("cabin_tunnel")
public class CabinTunnelMod {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_tunnel");

    public CabinTunnelMod() {
        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("CABIN Persistent Tunnel Miner loaded (default: Shift+Pickaxe 3x3x3 straight tunnel)");
    }

    @SubscribeEvent
    public void onServerAboutToStart(ServerAboutToStartEvent event) {
        TunnelConfigManager.load(event.getServer());
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        TunnelCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getFace() != null) {
            TunnelEngine.recordFace(player.m_20148_(), event.getFace());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        TunnelEngine.onBlockBreak(event);
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        TunnelEngine.onEntityJoinLevel(event);
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TunnelEngine.clearTransient(player.m_20148_());
        }
    }
}
