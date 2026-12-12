package gg.vape.service.zeus;

import gg.vape.service.http.LegacyHttpServer;
import gg.vape.service.http.NettyHttpHandler;
import gg.vape.service.store.FileStore;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.timeout.ReadTimeoutHandler;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Decides whether a freshly accepted connection speaks HTTP or Zeus, so both
 * protocols can share one listening port.
 *
 * <p>The probe is the first four bytes. Every HTTP request begins with a method
 * token padded to four characters ("GET ", "POST", "HEAD", "PUT ", "DELE",
 * "OPTI", "PATC", "CONN", "TRAC"). A Zeus frame begins with a varint frame
 * length followed by a varint packet id; the id never exceeds 31, while all of
 * the bytes above have a second byte of at least 0x41, so the two can never be
 * confused.
 *
 * <p>After the pipeline is rewired this handler forwards the buffered bytes to
 * the new handlers and removes itself.
 */
final class ProtocolSniffer extends ByteToMessageDecoder {
    private static final int PROBE_BYTES = 4;
    private static final int MAX_HTTP_CONTENT_LENGTH = 1 << 20;
    private static final int ZEUS_READ_TIMEOUT_SECONDS = 45;

    private static final byte[][] HTTP_STARTS = {
            "GET ".getBytes(StandardCharsets.US_ASCII),
            "POST".getBytes(StandardCharsets.US_ASCII),
            "HEAD".getBytes(StandardCharsets.US_ASCII),
            "PUT ".getBytes(StandardCharsets.US_ASCII),
            "DELE".getBytes(StandardCharsets.US_ASCII),
            "OPTI".getBytes(StandardCharsets.US_ASCII),
            "PATC".getBytes(StandardCharsets.US_ASCII),
            "CONN".getBytes(StandardCharsets.US_ASCII),
            "TRAC".getBytes(StandardCharsets.US_ASCII)
    };

    private final FileStore store;
    private final ZeusSessions sessions;
    private final LegacyHttpServer httpRouter;

    ProtocolSniffer(FileStore store, ZeusSessions sessions, LegacyHttpServer httpRouter) {
        this.store = store;
        this.sessions = sessions;
        this.httpRouter = httpRouter;
    }

    @Override
    protected void decode(ChannelHandlerContext context, ByteBuf input, List<Object> output) {
        // A frame or request line is always longer than the probe, so waiting
        // for four bytes never delays a real client.
        if (input.readableBytes() < PROBE_BYTES) return;
        final int start = input.readerIndex();
        if (looksLikeHttp(input, start)) {
            context.pipeline()
                    .addLast(new HttpServerCodec())
                    .addLast(new HttpObjectAggregator(MAX_HTTP_CONTENT_LENGTH))
                    .addLast(new NettyHttpHandler(httpRouter));
        } else {
            context.pipeline()
                    .addLast(new ReadTimeoutHandler(ZEUS_READ_TIMEOUT_SECONDS))
                    .addLast(new ZeusFrameDecoder())
                    .addLast(new ZeusClientHandler(store, sessions));
        }
        // The new handlers sit behind this one; hand over what was already read
        // and drop out of the pipeline.
        // Copied into a fresh buffer on purpose: the retained-slice helpers do
        // not behave the same across netty 4.0 (payload build) and 4.1, and the
        // copy only happens once per connection.
        byte[] pending = new byte[input.readableBytes()];
        input.readBytes(pending);
        context.fireChannelRead(Unpooled.wrappedBuffer(pending));
        context.pipeline().remove(this);
    }

    private static boolean looksLikeHttp(ByteBuf input, int start) {
        for (byte[] marker : HTTP_STARTS) {
            boolean matched = true;
            for (int index = 0; index < PROBE_BYTES; index++) {
                if (input.getByte(start + index) != marker[index]) {
                    matched = false;
                    break;
                }
            }
            if (matched) return true;
        }
        return false;
    }
}
