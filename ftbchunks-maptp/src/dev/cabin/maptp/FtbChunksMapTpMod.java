package dev.cabin.maptp;

import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("ftbchunks_maptp")
public class FtbChunksMapTpMod {
    private static final Logger LOGGER = LoggerFactory.getLogger("ftbchunks_maptp");

    public FtbChunksMapTpMod() {
        LOGGER.info("FTB Chunks Map TP Unlocker loaded (non-OP map/waypoint TP with 5s warmup + client UI unlock)");
    }
}
