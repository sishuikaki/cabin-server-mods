package dev.cabin.whitelist.mixin;

import com.mojang.brigadier.CommandDispatcher;
import dev.cabin.whitelist.OfflineWhitelistHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.WhitelistCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = WhitelistCommand.class, remap = false)
public abstract class WhitelistCommandMixin {

    @Inject(
        method = "m_139201_(Lcom/mojang/brigadier/CommandDispatcher;)V",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private static void cabin$registerSplitPermissionWhitelist(
            CommandDispatcher<CommandSourceStack> dispatcher,
            CallbackInfo ci) {
        OfflineWhitelistHelper.registerWhitelistCommand(dispatcher);
        ci.cancel();
    }
}
