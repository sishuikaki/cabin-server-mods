package dev.cabin.netflush;

import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("cabin_net_flush")
public class CabinNetFlushMod {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_net_flush");

    public CabinNetFlushMod() {
        LOGGER.info(
            "CABIN Net Flush v1.0.0 loaded (pure server-side tick-coalesced Netty flush consolidation: maxBytes={}, maxWrites={})",
            CabinFlushHandler.MAX_BUFFERED_BYTES,
            CabinFlushHandler.MAX_BUFFERED_WRITES
        );
    }
}
