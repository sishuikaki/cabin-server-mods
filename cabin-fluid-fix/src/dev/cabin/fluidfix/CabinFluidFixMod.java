package dev.cabin.fluidfix;

import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("cabin_fluid_fix")
public class CabinFluidFixMod {
    private static final Logger LOGGER = LoggerFactory.getLogger("cabin_fluid_fix");

    public CabinFluidFixMod() {
        LOGGER.info("CABIN Fluid Filling Fix v1.0.0 loaded (GenericItemFilling single-item stack split)");
    }
}
