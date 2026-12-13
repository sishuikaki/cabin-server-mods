package dev.cabin.netflush;

import dev.cabin.netflush.mixin.ServerConnectionListenerAccessor;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerConnectionListener;

import java.util.List;

public final class CabinNetFlush {
    private CabinNetFlush() {
    }

    public static void beginTick(Channel channel) {
        if (channel == null) {
            return;
        }
        ChannelHandler h = channel.pipeline().get(CabinFlushHandler.HANDLER_NAME);
        if (h instanceof CabinFlushHandler flushHandler) {
            flushHandler.beginTick();
        }
    }

    public static void endTick(Channel channel) {
        if (channel == null) {
            return;
        }
        ChannelHandler h = channel.pipeline().get(CabinFlushHandler.HANDLER_NAME);
        if (h instanceof CabinFlushHandler flushHandler) {
            flushHandler.endTick();
        }
    }

    public static void forceFlush(Channel channel) {
        if (channel == null) {
            return;
        }
        ChannelHandler h = channel.pipeline().get(CabinFlushHandler.HANDLER_NAME);
        if (h instanceof CabinFlushHandler flushHandler) {
            flushHandler.forceFlush();
        }
    }

    public static void beginTickAll(MinecraftServer server) {
        if (server == null) {
            return;
        }
        ServerConnectionListener listener = server.m_129919_();
        if (listener == null) {
            return;
        }
        List<Connection> connections = ((ServerConnectionListenerAccessor) listener).cabin$getConnections();
        if (connections == null || connections.isEmpty()) {
            return;
        }
        synchronized (connections) {
            for (int i = 0, n = connections.size(); i < n; i++) {
                beginTick(connections.get(i).channel());
            }
        }
    }

    public static void endTickAll(MinecraftServer server) {
        if (server == null) {
            return;
        }
        ServerConnectionListener listener = server.m_129919_();
        if (listener == null) {
            return;
        }
        List<Connection> connections = ((ServerConnectionListenerAccessor) listener).cabin$getConnections();
        if (connections == null || connections.isEmpty()) {
            return;
        }
        synchronized (connections) {
            for (int i = 0, n = connections.size(); i < n; i++) {
                endTick(connections.get(i).channel());
            }
        }
    }
}
