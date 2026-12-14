package dev.cabin.trialsnetfix.mixin;

import dev.cabin.trialsnetfix.TrialsNetfixStats;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.salju.trialstowers.block.TrialSpawnerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Objects;

@Mixin(value = TrialSpawnerEntity.class, remap = false)
public abstract class TrialSpawnerEntityMixin {
    @Shadow(remap = false) private String table;
    @Shadow(remap = false) private ItemStack egg;
    @Shadow(remap = false) private boolean disableEffects;
    @Shadow(remap = false) private boolean isActive;
    @Shadow(remap = false) private int d;
    @Shadow(remap = false) private int cd;
    @Shadow(remap = false) private int e;
    @Shadow(remap = false) private int k;

    @Unique private boolean cabin$initialized;
    @Unique private BlockState cabin$lastState;
    @Unique private String cabin$lastTable;
    @Unique private ItemStack cabin$lastEgg;
    @Unique private boolean cabin$lastDisableEffects;
    @Unique private boolean cabin$lastIsActive;
    @Unique private int cabin$lastD;
    @Unique private int cabin$lastCd;
    @Unique private int cabin$lastE;
    @Unique private int cabin$lastK;
    @Unique private int cabin$cdSkipTicks;

    @Unique
    private static boolean cabin$sameStack(ItemStack a, ItemStack b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return ItemStack.m_41728_(a, b);
    }

    @Unique
    private void cabin$snapshot(BlockState state) {
        this.cabin$initialized = true;
        this.cabin$lastState = state;
        this.cabin$lastTable = this.table;
        this.cabin$lastEgg = (this.egg == null) ? null : this.egg.m_41777_();
        this.cabin$lastDisableEffects = this.disableEffects;
        this.cabin$lastIsActive = this.isActive;
        this.cabin$lastD = this.d;
        this.cabin$lastCd = this.cd;
        this.cabin$lastE = this.e;
        this.cabin$lastK = this.k;
        this.cabin$cdSkipTicks = 0;
    }

    @Inject(
        method = "m_142466_(Lnet/minecraft/nbt/CompoundTag;)V",
        at = @At("TAIL"),
        remap = false
    )
    private void cabin$snapshotAfterLoad(CompoundTag tag, CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        this.cabin$snapshot(self.m_58900_());
    }

    @Inject(
        method = "updateBlock()V",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void cabin$skipRedundantUpdateBlock(CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        BlockState currentState = self.m_58900_();
        if (!this.cabin$initialized) {
            this.cabin$snapshot(currentState);
            TrialsNetfixStats.recordSpawner(true);
            return;
        }
        boolean coreChanged = currentState != this.cabin$lastState
            || !Objects.equals(this.table, this.cabin$lastTable)
            || !cabin$sameStack(this.egg, this.cabin$lastEgg)
            || this.disableEffects != this.cabin$lastDisableEffects
            || this.isActive != this.cabin$lastIsActive
            || this.d != this.cabin$lastD
            || this.e != this.cabin$lastE
            || this.k != this.cabin$lastK;
        if (coreChanged) {
            this.cabin$snapshot(currentState);
            TrialsNetfixStats.recordSpawner(true);
            return;
        }
        if (this.cd != this.cabin$lastCd) {
            if (this.cd == 0 || this.cabin$lastCd == 0 || ++this.cabin$cdSkipTicks >= 20) {
                this.cabin$snapshot(currentState);
                TrialsNetfixStats.recordSpawner(true);
                return;
            }
        }
        TrialsNetfixStats.recordSpawner(false);
        ci.cancel();
    }
}
