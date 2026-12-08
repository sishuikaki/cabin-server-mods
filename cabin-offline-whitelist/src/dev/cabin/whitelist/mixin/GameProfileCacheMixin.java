package dev.cabin.whitelist.mixin;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.GameProfileRepository;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.players.GameProfileCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;
import java.util.UUID;

@Mixin(value = GameProfileCache.class, remap = false)
public abstract class GameProfileCacheMixin {

    @Shadow(remap = false)
    private static boolean f_10965_;

    @Inject(
        method = "m_10993_(Lcom/mojang/authlib/GameProfileRepository;Ljava/lang/String;)Ljava/util/Optional;",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private static void cabin$skipMojangLookupWhenOffline(
            GameProfileRepository repository,
            String name,
            CallbackInfoReturnable<Optional<GameProfile>> cir) {
        if (!f_10965_ && name != null && !name.isEmpty()) {
            UUID offlineUuid = UUIDUtil.m_235879_(name);
            cir.setReturnValue(Optional.of(new GameProfile(offlineUuid, name)));
        }
    }

    @Inject(
        method = "m_10996_(Ljava/lang/String;)Ljava/util/Optional;",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void cabin$resolveExactOfflineProfile(
            String name,
            CallbackInfoReturnable<Optional<GameProfile>> cir) {
        if (!f_10965_ && name != null && !name.isEmpty()) {
            UUID offlineUuid = UUIDUtil.m_235879_(name);
            GameProfileCache self = (GameProfileCache) (Object) this;
            Optional<GameProfile> existing = self.m_11002_(offlineUuid);
            if (existing.isPresent() && name.equals(existing.get().getName())) {
                cir.setReturnValue(existing);
                return;
            }
            GameProfile profile = new GameProfile(offlineUuid, name);
            self.m_10991_(profile);
            cir.setReturnValue(Optional.of(profile));
        }
    }
}
