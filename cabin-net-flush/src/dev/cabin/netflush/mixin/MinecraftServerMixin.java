package dev.cabin.netflush.mixin;

import dev.cabin.netflush.CabinNetFlush;
import dev.cabin.netflush.CabinNetFlushStats;
import dev.cabin.netflush.CabinWorldSnapshot;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(value = MinecraftServer.class, remap = false)
public abstract class MinecraftServerMixin {
    @Inject(
        method = "m_5703_(Ljava/util/function/BooleanSupplier;)V",
        at = @At("HEAD"),
        remap = false
    )
    private void cabin$beginNetworkTick(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        CabinNetFlush.beginTickAll((MinecraftServer) (Object) this);
    }

    @Inject(
        method = "m_5703_(Ljava/util/function/BooleanSupplier;)V",
        at = @At("RETURN"),
        remap = false
    )
    private void cabin$endNetworkTick(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        CabinNetFlush.endTickAll(server);
        CabinNetFlushStats.onServerTick();
        CabinWorldSnapshot.onServerTick(server);
    }
}
