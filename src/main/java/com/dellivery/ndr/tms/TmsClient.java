package com.dellivery.ndr.tms;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.function.Predicate;

/** One instance per tenant key. The caller saves the idempotency key in the outbox BEFORE write(). */
public class TmsClient {
    public enum Status { DONE, MISMATCH, REJECTED, UNKNOWN }
    public record Result(Status status, String body) {}

    private static final int ATTEMPTS = 4;
    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5)).build();
    private final String baseUrl, apiKey;
    private final RateLimiter limiter;
    private final Duration timeout;
    private final long backoffMs;

    public TmsClient(String baseUrl, String apiKey, RateLimiter limiter, Duration timeout, long backoffMs) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.limiter = limiter;
        this.timeout = timeout;
        this.backoffMs = backoffMs;
    }

    /** applied: does this shipment JSON show the change we asked for? */
    public Result write(String awb, String action, String json, String idempotencyKey,
                        Predicate<String> applied) throws InterruptedException {
        HttpRequest request = builder("/v1/shipments/" + awb + "/" + action)
                .header("Content-Type", "application/json")
                .header("Idempotency-Key", idempotencyKey)
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
        HttpResponse<String> response = send(request);
        if (response != null && response.statusCode() < 300) {
            String body = response.body();
            return new Result(applied.test(body) ? Status.DONE : Status.MISMATCH, body);
        }
        if (response != null && response.statusCode() < 500 && response.statusCode() != 429) {
            return new Result(Status.REJECTED, response.body());
        }
        // Outcome unclear: the write may have landed, so ask the TMS.
        HttpResponse<String> check = send(builder("/v1/shipments/" + awb).GET().build());
        if (check != null && check.statusCode() == 200 && applied.test(check.body())) {
            return new Result(Status.DONE, check.body());
        }
        return new Result(Status.UNKNOWN, null);
    }

    /** Background jobs check this so they never use up the budget customers need. */
    public int spare() { return limiter.spare(); }

    /** Body of a successful GET, or null. */
    public String get(String path) throws InterruptedException {
        HttpResponse<String> r = send(builder(path).GET().build());
        if (r != null && r.statusCode() == 200) return r.body(); System.out.println("TMS GET failed: " + (r == null ? "no response" : r.statusCode())); return null;
    }

    private HttpRequest.Builder builder(String path) {
        return HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(timeout)
                .header("Authorization", "Bearer " + apiKey);
    }

    /** Retries network errors, 429 and 5xx with the identical request. Null means no response at all. */
    private HttpResponse<String> send(HttpRequest request) throws InterruptedException {
        HttpResponse<String> last = null;
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            limiter.acquire();
            long wait = backoffMs << (attempt - 1);
            try {
                last = http.send(request, HttpResponse.BodyHandlers.ofString());
                int code = last.statusCode();
                if (code != 429 && code < 500) return last;
                if (code == 429) {
                    wait = last.headers().firstValueAsLong("Retry-After").orElse(2) * 1000;
                }
            } catch (IOException e) {
                last = null;
            }
            if (attempt < ATTEMPTS) Thread.sleep(wait);
        }
        return last;
    }
}


