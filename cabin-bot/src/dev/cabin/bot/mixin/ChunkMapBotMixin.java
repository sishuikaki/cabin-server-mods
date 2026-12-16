package dev.cabin.bot.mixin;

import dev.cabin.bot.CabinBotPlayer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChunkMap.class, remap = false)
public abstract class ChunkMapBotMixin {
    @Inject(
        method = "m_140329_(Lnet/minecraft/server/level/ServerPlayer;)Z",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void cabin$skipBotViewDistanceLoading(ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        if (player instanceof CabinBotPlayer) {
            cir.setReturnValue(true);
        }
    }
}
