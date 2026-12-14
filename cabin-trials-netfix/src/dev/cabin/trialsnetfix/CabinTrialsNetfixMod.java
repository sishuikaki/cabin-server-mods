package dev.cabin.trialsnetfix;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("cabin_trials_netfix")
public class CabinTrialsNetfixMod {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_trials_netfix");

    public CabinTrialsNetfixMod() {
        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("CABIN Trials Netfix v1.1.0 loaded (suppressing redundant 20Hz TrialSpawner/TrialVault sync packets + 5m stats)");
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        TrialsNetfixStats.onServerTick(event);
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        TrialsNetfixStats.onServerStopping(event);
    }
}
