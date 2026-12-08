package dev.cabin.whitelist;

import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("cabin_offline_whitelist")
public class CabinOfflineWhitelistMod {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_offline_whitelist");

    public CabinOfflineWhitelistMod() {
        LOGGER.info("CABIN Offline Whitelist loaded (offline v3 UUID resolution + non-OP /whitelist add & list)");
    }
}
