package gg.vape.service.http;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.FullHttpRequest;

/**
 * Hands aggregated HTTP requests to the shared router. The router replies and
 * closes the exchange itself, so this handler only forwards.
 */
public final class NettyHttpHandler extends SimpleChannelInboundHandler<FullHttpRequest> {
    private final LegacyHttpServer router;

    public NettyHttpHandler(LegacyHttpServer router) {
        this.router = router;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext context, FullHttpRequest request) {
        router.dispatch(new NettyHttpExchange(request, context));
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
        context.close();
    }
}
