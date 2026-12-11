package dev.cabin.fluidfix.mixin;

import com.simibubi.create.content.fluids.transfer.GenericItemFilling;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = GenericItemFilling.class, remap = false)
public abstract class GenericItemFillingMixin {

    @ModifyVariable(
        method = "getRequiredAmountForItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraftforge/fluids/FluidStack;)I",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 0,
        remap = false
    )
    private static ItemStack cabin$splitStackForRequiredAmount(ItemStack stack) {
        if (stack != null && stack.m_41613_() > 1) {
            ItemStack single = stack.m_41777_();
            single.m_41764_(1);
            return single;
        }
        return stack;
    }
}
