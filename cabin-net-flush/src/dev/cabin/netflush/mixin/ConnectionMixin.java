package dev.cabin.netflush.mixin;

import dev.cabin.netflush.CabinFlushHandler;
import dev.cabin.netflush.CabinNetFlush;
import io.netty.channel.Channel;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.local.LocalChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Connection.class, remap = false)
public abstract class ConnectionMixin {
    @Shadow(remap = false)
    private Channel f_129468_;

    @Inject(
        method = "m_264299_(Lio/netty/channel/ChannelPipeline;Lnet/minecraft/network/protocol/PacketFlow;)V",
        at = @At("TAIL"),
        remap = false
    )
    private static void cabin$installFlushHandler(ChannelPipeline pipeline, PacketFlow flow, CallbackInfo ci) {
        if (flow == PacketFlow.SERVERBOUND
            && pipeline.channel() != null
            && !(pipeline.channel() instanceof LocalChannel)
            && pipeline.get(CabinFlushHandler.HANDLER_NAME) == null) {
            pipeline.addFirst(CabinFlushHandler.HANDLER_NAME, new CabinFlushHandler());
        }
    }

    @Inject(
        method = "m_129483_()V",
        at = @At(value = "INVOKE", target = "Lio/netty/channel/Channel;flush()Lio/netty/channel/Channel;"),
        remap = false
    )
    private void cabin$endTickBeforeFlush(CallbackInfo ci) {
        CabinNetFlush.endTick(this.f_129468_);
    }

    @Inject(
        method = "m_129540_()V",
        at = @At("HEAD"),
        remap = false
    )
    private void cabin$forceFlushOnReadOnly(CallbackInfo ci) {
        CabinNetFlush.forceFlush(this.f_129468_);
    }
}
