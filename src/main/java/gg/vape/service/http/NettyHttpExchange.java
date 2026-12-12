package gg.vape.service.http;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.handler.codec.http.QueryStringDecoder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Adapts a netty {@link FullHttpRequest} to {@link HttpExchangeAdapter}.
 *
 * <p>The response is buffered: the router always ends a request with
 * {@code sendResponseHeaders -> responseBody().write -> close()}, so {@link
 * #close()} assembles the final response, writes it and closes the connection.
 * One request per connection is enough here — the loader opens a fresh socket
 * for every call and the in-game client polls on its own schedule.
 */
final class NettyHttpExchange implements HttpExchangeAdapter {
    private final ChannelHandlerContext context;
    private final String method;
    private final String path;
    private final byte[] body;
    private final Map<String, String> headers = new LinkedHashMap<>();
    private ByteArrayOutputStream response;
    private int status = 200;

    NettyHttpExchange(FullHttpRequest request, ChannelHandlerContext context) {
        this.context = context;
        // getMethod()/getUri(), not method()/uri(): the short names only exist
        // in netty 4.1, while this source is also compiled against the 4.0.23
        // that ships with the 1.8.9 payload. 4.1 keeps the old names.
        this.method = request.getMethod().name();
        this.path = new QueryStringDecoder(request.getUri()).path();
        // Snapshot the payload without touching readerIndex: the aggregator owns
        // the buffer and releases it once this handler returns.
        ByteBuf content = request.content();
        this.body = new byte[content.readableBytes()];
        content.getBytes(content.readerIndex(), body);
    }

    @Override
    public String requestMethod() {
        return method;
    }

    @Override
    public String requestPath() {
        return path;
    }

    @Override
    public InputStream requestBody() {
        return new ByteArrayInputStream(body);
    }

    @Override
    public void setResponseHeader(String name, String value) {
        headers.put(name, value);
    }

    @Override
    public void sendResponseHeaders(int status, long length) {
        this.status = status;
    }

    @Override
    public OutputStream responseBody() {
        if (response == null) response = new ByteArrayOutputStream(256);
        return response;
    }

    @Override
    public void close() {
        byte[] payload = response == null ? new byte[0] : response.toByteArray();
        FullHttpResponse full = new DefaultFullHttpResponse(
                HttpVersion.HTTP_1_1,
                HttpResponseStatus.valueOf(status),
                Unpooled.wrappedBuffer(payload));
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            full.headers().set(entry.getKey(), entry.getValue());
        }
        // Header names as literals, not HttpHeaderNames/HttpHeaderValues: those
        // constants only exist in netty 4.1, while the same source is also
        // compiled against the 4.0.23 that ships with the 1.8.9 payload.
        // set() rather than setInt(): the typed setter is 4.1-only as well.
        full.headers().set("Content-Length", payload.length);
        full.headers().set("Connection", "close");
        context.writeAndFlush(full).addListener(ChannelFutureListener.CLOSE);
    }
}
