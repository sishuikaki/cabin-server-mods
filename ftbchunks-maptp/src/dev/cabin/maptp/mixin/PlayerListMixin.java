package dev.cabin.maptp.mixin;

import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = PlayerList.class, remap = false)
public abstract class PlayerListMixin {
    @ModifyVariable(
        method = "m_11226_(Lnet/minecraft/server/level/ServerPlayer;I)V",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 0,
        remap = false
    )
    private int cabin$raiseClientUiPermLevel(int permLevel) {
        return Math.max(permLevel, 2);
    }
}
