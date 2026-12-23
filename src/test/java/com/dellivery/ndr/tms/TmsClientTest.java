package com.dellivery.ndr.tms;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TmsClientTest {
    private HttpServer server;
    private final List<String> keys = new ArrayList<>();

    /** Fake TMS. Each step is a status code, or 0 to drop the connection. */
    private TmsClient fake(String body, int... steps) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            int step = steps[Math.min(keys.size(), steps.length - 1)];
            keys.add(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
            exchange.getRequestBody().readAllBytes();
            if (step != 0) {
                byte[] out = body.getBytes();
                exchange.sendResponseHeaders(step, out.length);
                exchange.getResponseBody().write(out);
            }
            exchange.close();
        });
        server.start();
        return new TmsClient("http://127.0.0.1:" + server.getAddress().getPort(), "k",
                new RateLimiter(100, 1000), Duration.ofSeconds(2), 1);
    }

    @AfterEach
    void stop() { server.stop(0); }

    @Test
    void retries500WithSameKey() throws Exception {
        var result = fake("ok", 500, 200).write("A", "reattempt", "{}", "c1-1", b -> true);
        assertEquals(TmsClient.Status.DONE, result.status());
        assertEquals(List.of("c1-1", "c1-1"), keys);
    }

    @Test
    void lostResponseIsRetriedWithSameKey() throws Exception {
        var result = fake("ok", 0, 200).write("A", "reattempt", "{}", "c1-1", b -> true);
        assertEquals(TmsClient.Status.DONE, result.status());
        assertEquals(List.of("c1-1", "c1-1"), keys);
    }

    @Test
    void ignoredChangeIsNotReportedAsDone() throws Exception {
        var result = fake("morning", 200).write("A", "reattempt", "{}", "c1-1", b -> b.equals("evening"));
        assertEquals(TmsClient.Status.MISMATCH, result.status());
    }
}
