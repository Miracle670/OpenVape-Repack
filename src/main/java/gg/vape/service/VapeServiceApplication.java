package gg.vape.service;

import gg.vape.service.http.LegacyHttpServer;
import gg.vape.service.store.FileStore;
import gg.vape.service.zeus.ZeusServer;
import java.util.concurrent.CountDownLatch;

public final class VapeServiceApplication {
    private VapeServiceApplication() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && (args[0].equals("--help") || args[0].equals("-h"))) {
            printUsage(System.out);
            return;
        }

        final ServiceConfig config;
        try {
            config = ServiceConfig.fromArguments(args);
        } catch (IllegalArgumentException exception) {
            System.err.println("Error: " + exception.getMessage());
            printUsage(System.err);
            System.exit(2);
            return;
        }
        FileStore store = new FileStore(config.dataFile());
        // Passing the same port for both options means "serve REST and Zeus on a
        // single socket": the netty listener owns the port and the HTTP router is
        // attached to it, so nothing else is bound.
        final boolean combined = config.httpPort() == config.zeusPort();
        final LegacyHttpServer httpServer = new LegacyHttpServer(config.bindAddress(),
                combined ? 0 : config.httpPort(), store);
        final ZeusServer zeusServer = new ZeusServer(config.bindAddress(),
                config.zeusPort(), store, combined ? httpServer : null);

        httpServer.start();
        zeusServer.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            httpServer.close();
            zeusServer.close();
        }, "vape-service-shutdown"));

        if (combined) {
            System.out.printf("Vape experimental service started: http+zeus://%s:%d (single port), data=%s%n",
                    config.bindAddress(), config.zeusPort(),
                    config.dataFile().toAbsolutePath());
        } else {
            System.out.printf("Vape experimental service started: http://%s:%d, zeus://%s:%d, data=%s%n",
                    config.bindAddress(), config.httpPort(), config.bindAddress(), config.zeusPort(),
                    config.dataFile().toAbsolutePath());
        }
        new CountDownLatch(1).await();
    }

    private static void printUsage(java.io.PrintStream output) {
        output.println("Usage: java -jar <service.jar> [options]");
        output.println("  --bind-address <address>  Bind address (default: 127.0.0.1)");
        output.println("  --http-port <port>        HTTP port (default: 8080)");
        output.println("  --zeus-port <port>        Zeus port (default: 8091)");
        output.println("                            Set both to the same value to serve HTTP");
        output.println("                            and Zeus on a single socket.");
        output.println("  --data-file <path>        Data file (default: data/vape-service.json)");
        output.println("  --help                    Show this help");
    }
}
