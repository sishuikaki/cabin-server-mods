package dev.cabin.netflush.mixin;

import net.minecraft.network.Connection;
import net.minecraft.server.network.ServerConnectionListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(value = ServerConnectionListener.class, remap = false)
public interface ServerConnectionListenerAccessor {
    @Accessor(value = "f_9704_", remap = false)
    List<Connection> cabin$getConnections();
}
