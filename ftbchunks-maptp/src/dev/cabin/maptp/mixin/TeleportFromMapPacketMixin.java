package dev.cabin.maptp.mixin;

import dev.architectury.networking.NetworkManager;
import dev.ftb.mods.ftbchunks.net.TeleportFromMapPacket;
import dev.ftb.mods.ftbchunks.util.HeightUtils;
import dev.ftb.mods.ftbessentials.util.FTBEPlayerData;
import dev.ftb.mods.ftbessentials.util.TeleportPos;
import dev.ftb.mods.ftbessentials.util.WarmupCooldownTeleporter;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TeleportFromMapPacket.class, remap = false)
public abstract class TeleportFromMapPacketMixin {
    @Shadow(remap = false) @Final private BlockPos pos;
    @Shadow(remap = false) @Final private boolean unknownY;
    @Shadow(remap = false) @Final private ResourceKey<Level> dimension;

    @Inject(
        method = "handle(Ldev/architectury/networking/NetworkManager$PacketContext;)V",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void cabin$handleNonOpWithWarmup(NetworkManager.PacketContext context, CallbackInfo ci) {
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        // Keep vanilla instant teleport for real OPs (level >= 2)
        if (player.m_20310_(2)) {
            return;
        }

        ci.cancel();

        MinecraftServer server = player.m_20194_();
        if (server == null) {
            return;
        }
        ServerLevel level = server.m_129880_(this.dimension);
        if (level == null) {
            return;
        }

        int x = this.pos.m_123341_();
        int y = this.pos.m_123342_();
        int z = this.pos.m_123343_();
        if (this.unknownY) {
            ChunkAccess chunk = level.m_46745_(this.pos);
            int topY = chunk.m_5885_(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (topY == chunk.m_141937_() - 1) {
                player.m_5661_(Component.m_237113_("Cannot teleport to void!").m_130940_(ChatFormatting.RED), true);
                return;
            }
            BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos(x, topY + 2, z);
            int water = HeightUtils.getHeight(level, chunk, mpos);
            if (mpos.m_123342_() == -32767) {
                mpos.m_142448_(70);
            } else if (water != -32767) {
                mpos.m_142448_(Math.max(mpos.m_123342_(), water));
            }
            y = mpos.m_123342_() + 1;
        }

        TeleportPos dest = new TeleportPos(this.dimension, new BlockPos(x, y, z));
        FTBEPlayerData.getOrCreate(player).ifPresent(data -> {
            WarmupCooldownTeleporter teleporter = new WarmupCooldownTeleporter(data, p -> 0, p -> 5);
            TeleportPos.TeleportResult res = teleporter.teleport(player, p -> dest);
            if (res.isSuccess()) {
                player.m_5661_(Component.m_237113_("Teleporting in 5 seconds").m_130940_(ChatFormatting.YELLOW), true);
            } else {
                res.runCommand(player);
            }
        });
    }
}
