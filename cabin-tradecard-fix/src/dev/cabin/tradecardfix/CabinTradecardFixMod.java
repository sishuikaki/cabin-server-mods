package dev.cabin.tradecardfix;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("cabin_tradecard_fix")
public class CabinTradecardFixMod {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_tradecard_fix");

    public CabinTradecardFixMod() {
        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("CABIN Trade Card Name Fix v1.0.2 loaded (pure server-side translatable display.Name + Trading Machine & EMI recipe patching for CABIN trade/profession cards)");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onServerStarted(ServerStartedEvent event) {
        if (!TradeCardNameFixer.isMapReady()) {
            TradeCardNameFixer.rebuild(event.getServer());
        }
    }

    @SubscribeEvent
    public void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null && !TradeCardNameFixer.isMapReady()) {
            TradeCardNameFixer.rebuild(event.getPlayerList().m_7873_());
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TradeCardNameFixer.fixPlayerInventory(player);
        }
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().m_5776_() && event.getEntity() instanceof ItemEntity itemEntity) {
            ItemStack stack = itemEntity.m_32055_();
            if (TradeCardNameFixer.needsDisplayName(stack)) {
                ItemStack copy = stack.m_41777_();
                if (TradeCardNameFixer.ensureDisplayName(copy)) {
                    itemEntity.m_32045_(copy);
                }
            }
        }
    }
}
