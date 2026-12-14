package dev.cabin.netflush;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("cabin_net_flush")
public class CabinNetFlushMod {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_net_flush");

    public CabinNetFlushMod() {
        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info(
            "CABIN Net Flush v1.1.0 loaded (pure server-side tick-coalesced Netty flush consolidation + world-hourly telemetry: maxBytes={}, maxWrites={})",
            CabinFlushHandler.MAX_BUFFERED_BYTES,
            CabinFlushHandler.MAX_BUFFERED_WRITES
        );
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        CabinNetFlushStats.onServerStopping();
        CabinWorldSnapshot.onServerStopping();
    }
}
