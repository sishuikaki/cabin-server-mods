package dev.cabin.netflush;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufHolder;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.channel.EventLoop;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;

import java.util.concurrent.Future;

/**
 * Tick-coalesced Netty outbound flush consolidation handler for server-side PLAY connections.
 *
 * <p>Inspired by Netty's FlushConsolidationHandler / Krypton pattern: instead of flushing every
 * small entity-update packet immediately to TCP (with TCP_NODELAY enabled), consecutive writes
 * during an active server tick or read burst are coalesced until:
 * <ul>
 *   <li>buffered payload reaches {@link #MAX_BUFFERED_BYTES} (~3 full 1420B MSS frames), or</li>
 *   <li>buffered write count reaches {@link #MAX_BUFFERED_WRITES}, or</li>
 *   <li>the server tick / Netty read burst completes ({@link #endTick()} / {@link #channelReadComplete}), or</li>
 *   <li>a scheduled event-loop flush fires immediately after a between-tick burst.</li>
 * </ul>
 * Non-PLAY protocols (HANDSHAKING / STATUS / LOGIN) always flush immediately with zero delay.
 */
public class CabinFlushHandler extends ChannelDuplexHandler {
    public static final String HANDLER_NAME = "cabin_flush";
    public static final int MAX_BUFFERED_BYTES = 4096;
    public static final int MAX_BUFFERED_WRITES = 128;

    private volatile ChannelHandlerContext ctx;
    private volatile boolean batchingRequested;

    // Accessed strictly on the channel's EventLoop thread:
    private boolean readInProgress;
    private boolean tickBatching;
    private int pendingWrites;
    private int pendingBytes;
    private boolean flushPending;
    private Future<?> nextScheduledFlush;

    private final Runnable flushTask = () -> {
        this.nextScheduledFlush = null;
        ChannelHandlerContext c = this.ctx;
        if (c != null && this.flushPending) {
            this.doFlush(c);
        }
    };

    private final Runnable beginTickTask = () -> {
        this.tickBatching = true;
    };

    private final Runnable endTickTask = () -> {
        this.tickBatching = false;
        ChannelHandlerContext c = this.ctx;
        if (c != null && this.flushPending) {
            this.doFlush(c);
        }
    };

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) throws Exception {
        this.ctx = ctx;
        super.handlerAdded(ctx);
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext ctx) throws Exception {
        this.batchingRequested = false;
        this.tickBatching = false;
        this.cancelScheduledFlush();
        if (this.flushPending && ctx.channel().isOpen()) {
            this.doFlush(ctx);
        }
        this.ctx = null;
        super.handlerRemoved(ctx);
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        this.readInProgress = true;
        ctx.fireChannelRead(msg);
    }

    @Override
    public void channelReadComplete(ChannelHandlerContext ctx) throws Exception {
        this.readInProgress = false;
        if (!this.tickBatching && this.flushPending) {
            this.doFlush(ctx);
        }
        ctx.fireChannelReadComplete();
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        this.pendingWrites++;
        if (msg instanceof ByteBuf buf) {
            this.pendingBytes += buf.readableBytes();
        } else if (msg instanceof ByteBufHolder holder) {
            this.pendingBytes += holder.content().readableBytes();
        }
        ctx.write(msg, promise);
    }

    @Override
    public void flush(ChannelHandlerContext ctx) throws Exception {
        Channel channel = ctx.channel();
        if (channel.attr(Connection.f_129461_).get() != ConnectionProtocol.PLAY) {
            this.doFlush(ctx);
            return;
        }
        if (this.pendingWrites == 0) {
            ctx.flush();
            return;
        }
        if (this.pendingBytes >= MAX_BUFFERED_BYTES || this.pendingWrites >= MAX_BUFFERED_WRITES) {
            this.doFlush(ctx);
            return;
        }
        this.flushPending = true;
        if (this.tickBatching || this.readInProgress) {
            return;
        }
        if (this.nextScheduledFlush == null) {
            this.nextScheduledFlush = channel.eventLoop().submit(this.flushTask);
        }
    }

    @Override
    public void channelWritabilityChanged(ChannelHandlerContext ctx) throws Exception {
        if (!ctx.channel().isWritable() && this.flushPending) {
            this.doFlush(ctx);
        }
        ctx.fireChannelWritabilityChanged();
    }

    @Override
    public void disconnect(ChannelHandlerContext ctx, ChannelPromise promise) throws Exception {
        this.batchingRequested = false;
        this.tickBatching = false;
        if (this.flushPending) {
            this.doFlush(ctx);
        }
        ctx.disconnect(promise);
    }

    @Override
    public void close(ChannelHandlerContext ctx, ChannelPromise promise) throws Exception {
        this.batchingRequested = false;
        this.tickBatching = false;
        if (this.flushPending) {
            this.doFlush(ctx);
        }
        ctx.close(promise);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        this.batchingRequested = false;
        this.tickBatching = false;
        this.readInProgress = false;
        this.pendingWrites = 0;
        this.pendingBytes = 0;
        this.flushPending = false;
        this.cancelScheduledFlush();
        ctx.fireChannelInactive();
    }

    private void doFlush(ChannelHandlerContext ctx) {
        this.cancelScheduledFlush();
        this.pendingWrites = 0;
        this.pendingBytes = 0;
        this.flushPending = false;
        ctx.flush();
    }

    private void cancelScheduledFlush() {
        Future<?> future = this.nextScheduledFlush;
        if (future != null) {
            future.cancel(false);
            this.nextScheduledFlush = null;
        }
    }

    public void beginTick() {
        ChannelHandlerContext c = this.ctx;
        if (c == null || this.batchingRequested) {
            return;
        }
        Channel ch = c.channel();
        if (!ch.isActive() || ch.attr(Connection.f_129461_).get() != ConnectionProtocol.PLAY) {
            return;
        }
        this.batchingRequested = true;
        EventLoop loop = ch.eventLoop();
        if (loop.inEventLoop()) {
            this.beginTickTask.run();
        } else {
            loop.execute(this.beginTickTask);
        }
    }

    public void endTick() {
        ChannelHandlerContext c = this.ctx;
        if (c == null || !this.batchingRequested) {
            return;
        }
        this.batchingRequested = false;
        Channel ch = c.channel();
        if (!ch.isActive()) {
            return;
        }
        EventLoop loop = ch.eventLoop();
        if (loop.inEventLoop()) {
            this.endTickTask.run();
        } else {
            loop.execute(this.endTickTask);
        }
    }

    public void forceFlush() {
        this.batchingRequested = false;
        ChannelHandlerContext c = this.ctx;
        if (c == null) {
            return;
        }
        Channel ch = c.channel();
        if (!ch.isOpen()) {
            return;
        }
        EventLoop loop = ch.eventLoop();
        if (loop.inEventLoop()) {
            this.endTickTask.run();
        } else {
            loop.execute(this.endTickTask);
        }
    }
}
