package dev.cabin.bot.mixin;

import dev.cabin.bot.CabinBotPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = SleepStatus.class, remap = false)
public abstract class SleepStatusBotMixin {
    @ModifyVariable(
        method = "m_144007_(Ljava/util/List;)Z",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 0,
        remap = false
    )
    private List<ServerPlayer> cabin$excludeBotsFromUpdate(List<ServerPlayer> players) {
        return filterRealPlayers(players);
    }

    @ModifyVariable(
        method = "m_144004_(ILjava/util/List;)Z",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 0,
        remap = false
    )
    private List<ServerPlayer> cabin$excludeBotsFromDeepSleepCheck(List<ServerPlayer> players) {
        return filterRealPlayers(players);
    }

    private static List<ServerPlayer> filterRealPlayers(List<ServerPlayer> players) {
        if (players == null || players.isEmpty()) {
            return players;
        }
        boolean hasBot = false;
        for (ServerPlayer sp : players) {
            if (sp instanceof CabinBotPlayer) {
                hasBot = true;
                break;
            }
        }
        if (!hasBot) {
            return players;
        }
        List<ServerPlayer> filtered = new ArrayList<>(players.size());
        for (ServerPlayer sp : players) {
            if (!(sp instanceof CabinBotPlayer)) {
                filtered.add(sp);
            }
        }
        return filtered;
    }
}
