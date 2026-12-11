package dev.cabin.tradecardfix.mixin;

import dev.cabin.tradecardfix.TradeCardNameFixer;
import dev.ftb.mods.ftbquests.quest.reward.ItemReward;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.UUID;

@Mixin(value = ItemReward.class, remap = false)
public abstract class ItemRewardMixin {

    @Shadow(remap = false)
    private ItemStack item;

    @Inject(
        method = "writeNetData(Lnet/minecraft/network/FriendlyByteBuf;)V",
        at = @At("HEAD"),
        remap = false
    )
    private void cabin$fixRewardOnSync(FriendlyByteBuf buffer, CallbackInfo ci) {
        TradeCardNameFixer.ensureDisplayName(this.item);
    }

    @Inject(
        method = "claim(Lnet/minecraft/server/level/ServerPlayer;Z)V",
        at = @At("HEAD"),
        remap = false
    )
    private void cabin$fixRewardOnClaim(ServerPlayer player, boolean notify, CallbackInfo ci) {
        TradeCardNameFixer.ensureDisplayName(this.item);
    }

    @Inject(
        method = "automatedClaimPre(Lnet/minecraft/world/level/block/entity/BlockEntity;Ljava/util/List;Lnet/minecraft/util/RandomSource;Ljava/util/UUID;Lnet/minecraft/server/level/ServerPlayer;)Z",
        at = @At("HEAD"),
        remap = false
    )
    private void cabin$fixRewardOnAutomatedClaim(
        BlockEntity blockEntity,
        List<ItemStack> items,
        RandomSource random,
        UUID playerId,
        ServerPlayer player,
        CallbackInfoReturnable<Boolean> cir
    ) {
        TradeCardNameFixer.ensureDisplayName(this.item);
    }
}
