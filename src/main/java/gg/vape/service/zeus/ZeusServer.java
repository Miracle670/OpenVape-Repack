package gg.vape.service.zeus;

import gg.vape.service.http.LegacyHttpServer;
import gg.vape.service.store.FileStore;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.timeout.ReadTimeoutHandler;
import java.net.InetSocketAddress;

public final class ZeusServer implements AutoCloseable {
    private final String bindAddress;
    private final int port;
    private final FileStore store;
    private final ZeusSessions sessions = new ZeusSessions();
    // Non-null enables the single-port mode: this listener serves both the REST
    // API and Zeus, and the passed router answers the HTTP half.
    private final LegacyHttpServer httpRouter;
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel serverChannel;

    public ZeusServer(String bindAddress, int port, FileStore store) {
        this(bindAddress, port, store, null);
    }

    /**
     * @param httpRouter when non-null, HTTP requests arriving on this port are
     *                   routed to it instead of being rejected as Zeus frames.
     *                   The caller must not bind a separate HTTP listener in
     *                   that case.
     */
    public ZeusServer(String bindAddress, int port, FileStore store,
                      LegacyHttpServer httpRouter) {
        this.bindAddress = bindAddress;
        this.port = port;
        this.store = store;
        this.httpRouter = httpRouter;
    }

    public void start() throws InterruptedException {
        bossGroup = new NioEventLoopGroup(1,
                new io.netty.util.concurrent.DefaultThreadFactory(
                        "vape-zeus-boss", true));
        workerGroup = new NioEventLoopGroup(1,
                new io.netty.util.concurrent.DefaultThreadFactory(
                        "vape-zeus-worker", true));
        serverChannel = new ServerBootstrap()
                .group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel channel) {
                        if (httpRouter != null) {
                            // One port for both protocols: the sniffer installs
                            // its own read timeout on the Zeus branch only.
                            channel.pipeline().addLast(
                                    new ProtocolSniffer(store, sessions, httpRouter));
                            return;
                        }
                        channel.pipeline()
                                .addLast(new ReadTimeoutHandler(45))
                                .addLast(new ZeusFrameDecoder())
                                .addLast(new ZeusClientHandler(store, sessions));
                    }
                })
                .bind(new InetSocketAddress(bindAddress, port))
                .sync()
                .channel();
    }

    public int port() {
        if (serverChannel == null) {
            throw new IllegalStateException("Zeus server has not started");
        }
        return ((InetSocketAddress)serverChannel.localAddress()).getPort();
    }

    @Override
    public void close() {
        if (serverChannel != null) {
            serverChannel.close().syncUninterruptibly();
        }
        if (workerGroup != null) {
            workerGroup.shutdownGracefully().syncUninterruptibly();
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully().syncUninterruptibly();
        }
    }
}
