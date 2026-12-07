package dev.cabin.pvp.mixin;

import dev.cabin.pvp.PvpManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ServerPlayer.class, remap = false)
public abstract class ServerPlayerPvpMixin {
    @Inject(
        method = "m_7099_(Lnet/minecraft/world/entity/player/Player;)Z",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void cabin$enforceMutualPvp(Player other, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (self instanceof FakePlayer) {
            return;
        }
        if (other instanceof ServerPlayer otherSp && !(otherSp instanceof FakePlayer)) {
            if (!self.m_20148_().equals(otherSp.m_20148_()) && !PvpManager.canPvp(self, otherSp)) {
                cir.setReturnValue(false);
            }
        }
    }
}
