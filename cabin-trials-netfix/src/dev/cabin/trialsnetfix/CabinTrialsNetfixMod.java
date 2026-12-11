package dev.cabin.trialsnetfix;

import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("cabin_trials_netfix")
public class CabinTrialsNetfixMod {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_trials_netfix");

    public CabinTrialsNetfixMod() {
        LOGGER.info("CABIN Trials Netfix v1.0.0 loaded (suppressing redundant 20Hz TrialSpawner/TrialVault sync packets)");
    }
}
