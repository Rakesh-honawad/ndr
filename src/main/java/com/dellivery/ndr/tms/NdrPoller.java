package com.dellivery.ndr.tms;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableScheduling
public class NdrPoller {
    private final JsonMapper json = JsonMapper.builder().build();
    private final JdbcClient jdbc;
    private final TmsClient tms;
    private int page = 1;

    public NdrPoller(JdbcClient jdbc, @Value("${tms.base-url:https://d2fx6o52qv8n2b.cloudfront.net}") String url,
                     @Value("${tms.api-key:}") String key) {
        this.jdbc = jdbc; System.out.println("Poller key present: " + !key.isBlank());
        this.tms = key.isBlank() ? null
                : TmsClients.of(url, key);
    }

    @Scheduled(fixedDelay = 4000)
    public void poll() throws InterruptedException {
        if (tms == null || tms.spare() <= 12) return; // keep calls free for customers
        String body = tms.get("/v1/ndr?status=open&per_page=50&page=" + page);
        if (body == null) return; // same page next time
        JsonNode root = json.readTree(body);
        for (JsonNode e : root.path("data")) {
            jdbc.sql("insert into ndr_events (ndr_id, awb, payload, own) values (?, ?, cast(? as jsonb), true) "
                    + "on conflict (ndr_id) do update set own = true")
                .params(e.path("ndr_id").asString(""), e.path("awb").asString(""), e.toString())
                .update();
        }
        System.out.println("Polled page " + page + ": " + root.path("data").size() + " events"); JsonNode next = root.path("next_page");
        page = next.isNumber() ? next.asInt() : 1;
    }
}



