package gg.vape.service.http;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Adapts the JDK server's {@link HttpExchange} to {@link HttpExchangeAdapter}. */
final class JdkHttpExchange implements HttpExchangeAdapter {
    private final HttpExchange exchange;

    JdkHttpExchange(HttpExchange exchange) {
        this.exchange = exchange;
    }

    @Override
    public String requestMethod() {
        return exchange.getRequestMethod();
    }

    @Override
    public String requestPath() {
        return exchange.getRequestURI().getPath();
    }

    @Override
    public InputStream requestBody() {
        return exchange.getRequestBody();
    }

    @Override
    public void setResponseHeader(String name, String value) {
        exchange.getResponseHeaders().set(name, value);
    }

    @Override
    public void sendResponseHeaders(int status, long length) throws IOException {
        exchange.sendResponseHeaders(status, length);
    }

    @Override
    public OutputStream responseBody() throws IOException {
        return exchange.getResponseBody();
    }

    @Override
    public void close() {
        exchange.close();
    }
}
