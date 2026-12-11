package dev.cabin.tradecardfix.mixin;

import dev.cabin.tradecardfix.TradeCardNameFixer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerPlayer.class, remap = false)
public abstract class ServerPlayerMixin {

    @Inject(
        method = "m_143399_(Lnet/minecraft/world/inventory/AbstractContainerMenu;)V",
        at = @At("HEAD"),
        remap = false
    )
    private void cabin$fixMenuOnInit(AbstractContainerMenu menu, CallbackInfo ci) {
        TradeCardNameFixer.fixMenuSlots(menu);
    }
}
