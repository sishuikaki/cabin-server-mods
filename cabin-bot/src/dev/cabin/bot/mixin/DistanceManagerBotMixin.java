package dev.cabin.bot.mixin;

import dev.cabin.bot.BotManager;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.server.level.DistanceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DistanceManager.class, remap = false)
public abstract class DistanceManagerBotMixin {
    @Unique
    private boolean cabin$suppressBotLookup;

    @Shadow(remap = false)
    public abstract boolean m_140847_(long chunkPos);

    @Inject(
        method = "m_140847_(J)Z",
        at = @At("RETURN"),
        cancellable = true,
        remap = false
    )
    private void cabin$includeBotNaturalSpawnRange(long chunkPos, CallbackInfoReturnable<Boolean> cir) {
        if (this.cabin$suppressBotLookup || cir.getReturnValueZ()) {
            return;
        }
        if (BotManager.isChunkNearAnyActiveBot((DistanceManager) (Object) this, chunkPos)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(
        method = "m_140816_()I",
        at = @At("RETURN"),
        cancellable = true,
        remap = false
    )
    private void cabin$includeBotNaturalSpawnChunkCount(CallbackInfoReturnable<Integer> cir) {
        LongSet botChunks = BotManager.getActiveBotSpawnChunks((DistanceManager) (Object) this);
        if (botChunks == null || botChunks.isEmpty()) {
            return;
        }
        int baseCount = cir.getReturnValueI();
        if (baseCount == 0) {
            cir.setReturnValue(botChunks.size());
            return;
        }
        int extra = 0;
        this.cabin$suppressBotLookup = true;
        try {
            LongIterator it = botChunks.iterator();
            while (it.hasNext()) {
                if (!this.m_140847_(it.nextLong())) {
                    extra++;
                }
            }
        } finally {
            this.cabin$suppressBotLookup = false;
        }
        if (extra > 0) {
            cir.setReturnValue(baseCount + extra);
        }
    }
}
