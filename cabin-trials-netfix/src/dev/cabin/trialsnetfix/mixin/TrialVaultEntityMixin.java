package dev.cabin.trialsnetfix.mixin;

import dev.cabin.trialsnetfix.TrialsNetfixStats;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.salju.trialstowers.block.TrialVaultEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Objects;

@Mixin(value = TrialVaultEntity.class, remap = false)
public abstract class TrialVaultEntityMixin {
    @Shadow(remap = false) private String table;
    @Shadow(remap = false) private boolean isOminous;
    @Shadow(remap = false) private int cd;

    @Unique private boolean cabin$initialized;
    @Unique private BlockState cabin$lastState;
    @Unique private String cabin$lastTable;
    @Unique private boolean cabin$lastIsOminous;
    @Unique private int cabin$lastCd;
    @Unique private int cabin$cdSkipTicks;

    @Unique
    private void cabin$snapshot(BlockState state) {
        this.cabin$initialized = true;
        this.cabin$lastState = state;
        this.cabin$lastTable = this.table;
        this.cabin$lastIsOminous = this.isOminous;
        this.cabin$lastCd = this.cd;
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
            TrialsNetfixStats.recordVault(true);
            return;
        }
        boolean coreChanged = currentState != this.cabin$lastState
            || !Objects.equals(this.table, this.cabin$lastTable)
            || this.isOminous != this.cabin$lastIsOminous;
        if (coreChanged) {
            this.cabin$snapshot(currentState);
            TrialsNetfixStats.recordVault(true);
            return;
        }
        if (this.cd != this.cabin$lastCd) {
            if (this.cd == 0 || this.cabin$lastCd == 0 || ++this.cabin$cdSkipTicks >= 20) {
                this.cabin$snapshot(currentState);
                TrialsNetfixStats.recordVault(true);
                return;
            }
        }
        TrialsNetfixStats.recordVault(false);
        ci.cancel();
    }
}
