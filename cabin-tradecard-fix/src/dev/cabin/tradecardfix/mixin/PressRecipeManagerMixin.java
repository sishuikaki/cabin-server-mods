package dev.cabin.tradecardfix.mixin;

import dev.cabin.tradecardfix.TradeCardNameFixer;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "cofh.thermal.core.util.managers.machine.PressRecipeManager", remap = false)
public abstract class PressRecipeManagerMixin {

    @Inject(
        method = "refresh(Lnet/minecraft/world/item/crafting/RecipeManager;)V",
        at = @At("HEAD"),
        remap = false
    )
    private void cabin$patchPressRecipesBeforeRefresh(RecipeManager recipeManager, CallbackInfo ci) {
        TradeCardNameFixer.rebuildAndPatchPressRecipes(recipeManager);
    }
}
