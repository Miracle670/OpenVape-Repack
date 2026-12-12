package gg.vape.service.http;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Minimal view of an HTTP exchange, so the routing code in
 * {@link LegacyHttpServer} can run on either the JDK server
 * ({@code com.sun.net.httpserver}) or on netty.
 *
 * <p>Only the members the router actually touches are exposed. The JDK variant
 * is a one-to-one forwarder; the netty variant buffers the response and flushes
 * it when {@link #close()} runs, which mirrors how the router ends every request.
 */
public interface HttpExchangeAdapter {
    String requestMethod();

    /** Decoded path without the query string. */
    String requestPath();

    InputStream requestBody() throws IOException;

    void setResponseHeader(String name, String value);

    void sendResponseHeaders(int status, long length) throws IOException;

    OutputStream responseBody() throws IOException;

    /** Terminates the exchange; the netty variant writes the buffered response. */
    void close();
}
