package dev.cabin.tradecardfix.mixin;

import dev.cabin.tradecardfix.TradeCardNameFixer;
import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

@Mixin(value = AbstractContainerMenu.class, remap = false)
public abstract class AbstractContainerMenuMixin {

    @Shadow(remap = false)
    @Final
    public NonNullList<Slot> f_38839_;

    @Inject(
        method = "m_150429_()V",
        at = @At("HEAD"),
        remap = false
    )
    private void cabin$fixAllSlotsBeforeSync(CallbackInfo ci) {
        TradeCardNameFixer.fixMenuSlots((AbstractContainerMenu) (Object) this);
    }

    @Inject(
        method = "m_150407_(ILnet/minecraft/world/item/ItemStack;Ljava/util/function/Supplier;)V",
        at = @At("HEAD"),
        remap = false
    )
    private void cabin$fixSlotBeforeListeners(int slotIdx, ItemStack stack, Supplier<ItemStack> copySupplier, CallbackInfo ci) {
        if (TradeCardNameFixer.ensureDisplayName(stack) && slotIdx >= 0 && slotIdx < this.f_38839_.size()) {
            try {
                Slot slot = this.f_38839_.get(slotIdx);
                if (slot != null) {
                    slot.m_6654_();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    @Inject(
        method = "m_142503_(Lnet/minecraft/world/item/ItemStack;)V",
        at = @At("HEAD"),
        remap = false
    )
    private void cabin$fixCarriedStack(ItemStack stack, CallbackInfo ci) {
        TradeCardNameFixer.ensureDisplayName(stack);
    }
}
