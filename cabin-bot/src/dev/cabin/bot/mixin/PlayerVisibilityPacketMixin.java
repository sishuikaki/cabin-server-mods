package dev.cabin.bot.mixin;

import dev.ftb.mods.ftbchunks.net.PlayerVisibilityPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = PlayerVisibilityPacket.class, remap = false)
public abstract class PlayerVisibilityPacketMixin {
    @ModifyVariable(
        method = "syncToPlayers(Ljava/util/List;)V",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 0,
        remap = false
    )
    private static List<ServerPlayer> cabin$excludeFakePlayers(List<ServerPlayer> players) {
        if (players == null || players.isEmpty()) {
            return players;
        }
        boolean hasFake = false;
        for (ServerPlayer sp : players) {
            if (sp == null || sp instanceof FakePlayer) {
                hasFake = true;
                break;
            }
        }
        if (!hasFake) {
            return players;
        }
        List<ServerPlayer> filtered = new ArrayList<>(players.size());
        for (ServerPlayer sp : players) {
            if (sp != null && !(sp instanceof FakePlayer)) {
                filtered.add(sp);
            }
        }
        return filtered;
    }
}
