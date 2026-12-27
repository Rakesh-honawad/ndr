package com.dellivery.ndr.conversation;

import com.dellivery.ndr.tms.*;
import java.util.UUID;
import java.util.function.Predicate;
import javax.crypto.Cipher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class Jobs {
    private final JsonMapper json = JsonMapper.builder().build();
    private final JdbcClient jdbc;
    private final ConversationService service;
    private final String url;
    private final int minutes;

    public Jobs(JdbcClient jdbc, ConversationService service,
            @Value("${tms.base-url:https://d2fx6o52qv8n2b.cloudfront.net}") String url,
            @Value("${reminder.minutes:30}") int minutes) {
        this.jdbc = jdbc;
        this.service = service;
        this.url = url;
        this.minutes = minutes;
    }

    @Value("${TMS_API_KEY:}")
    private String tmsKey;

    /** Start chats for new failures only, skipping phones that opted out. */
    @Scheduled(fixedDelay = 10_000)
    public void autoStart() {
        if (tmsKey.isBlank() || TmsClients.of(url, tmsKey).spare() <= 10) return;
        var awbs = jdbc.sql("""
                select e.awb from ndr_events e
                where e.own and cast(e.payload->>'attempted_at' as timestamptz) > now() - interval '2 hours'
                  and not exists (select 1 from conversations c where c.ndr_id = e.ndr_id)
                  and not exists (select 1 from conversations c join ndr_events o on o.ndr_id = c.ndr_id
                      where c.state = 'OPTED_OUT' and o.payload->'customer'->>'phone' = e.payload->'customer'->>'phone')
                limit 2
                """).query(String.class).list();
        for (String awb : awbs) {
            try {
                service.start(java.util.Map.of("awb", awb, "tms_api_key", tmsKey));
            } catch (Exception e) {
                System.out.println("Auto-start failed for " + awb + ": " + e.getClass().getSimpleName());
            }
        }
    }

    /** Repeat the last question once; if still silent, hand to the desk. */
    @Scheduled(fixedDelay = 30_000)
    public void remind() {
        var rows = jdbc.sql("""
                select c.id, m.body, exists(select 1 from timeline t where t.conversation_id = c.id
                  and t.event = 'reminder' and t.created_at > coalesce((select max(created_at) from messages
                  where conversation_id = c.id and sender = 'customer'), '-infinity')) as reminded
                from conversations c join lateral (select sender, body, created_at from messages
                  where conversation_id = c.id order by id desc limit 1) m on true
                where c.state in ('COLLECTING', 'CONFIRMING') and m.sender = 'agent'
                  and m.created_at < now() - make_interval(mins => cast(? as int))
                  and not exists (select 1 from ndr_events mine
                      join ndr_events other on other.payload->'customer'->>'phone' = mine.payload->'customer'->>'phone'
                      join conversations o on o.ndr_id = other.ndr_id
                      where mine.ndr_id = c.ndr_id and o.tenant_key_enc = c.tenant_key_enc
                        and o.state = 'OPTED_OUT')
                """).param(minutes).query().listOfRows();
        for (var r : rows) {
            UUID id = (UUID) r.get("id");
            if ((Boolean) r.get("reminded")) {
                jdbc.sql("update conversations set state = 'HUMAN' where id = ?").param(id).update();
                event(id, "no response");
            } else {
                jdbc.sql("insert into messages (conversation_id, sender, body) values (?, 'agent', ?)")
                    .params(id, r.get("body")).update();
                event(id, "reminder");
            }
        }
    }

    /** Only the latest decision of a conversation is resent, always with its original key. */
    @Scheduled(fixedDelay = 60_000)
    public void resend() throws Exception {
        var rows = jdbc.sql("""
                select o.idempotency_key, o.action, o.payload::text as payload, c.id, c.awb, c.tenant_key_enc
                from outbox o join conversations c on c.id = o.conversation_id
                where o.status = 'pending' and o.attempts < 5 and o.created_at < now() - interval '2 minutes'
                  and o.idempotency_key = c.id::text || '-' || c.decision_no
                """).query().listOfRows();
        for (var r : rows) {
            String action = (String) r.get("action"), payload = (String) r.get("payload");
            String key = service.crypt(Cipher.DECRYPT_MODE, (String) r.get("tenant_key_enc"));
            var result = TmsClients.of(url, key).write((String) r.get("awb"), action, payload,
                    (String) r.get("idempotency_key"), applied(action, json.readTree(payload)));
            String status = switch (result.status()) {
                case DONE -> "done";
                case UNKNOWN -> "pending";
                default -> "failed";
            };
            jdbc.sql("update outbox set status = ?, attempts = attempts + 1 where idempotency_key = ?")
                .params(status, r.get("idempotency_key")).update();
            event((UUID) r.get("id"), "resend " + action + " " + result.status());
            if (status.equals("done")) confirmLate((UUID) r.get("id"));
        }
    }

    /** A delayed write landed: tell the customer, unless a person has taken the case. */
    private void confirmLate(UUID id) {
        var rows = jdbc.sql("""
                update conversations set state = 'RESOLVED' where id = ? and state = 'HUMAN'
                  and not exists (select 1 from timeline t where t.conversation_id = conversations.id and t.event in ('human takeover', 'customer asked for a person'))
                returning language
                """).param(id).query().listOfRows();
        if (rows.isEmpty()) return;
        jdbc.sql("insert into messages (conversation_id, sender, body) values (?, 'agent', ?)")
            .params(id, Fallback.get("ALL_SET", String.valueOf(rows.get(0).get("language")))).update();
    }

    private Predicate<String> applied(String action, JsonNode p) {
        return body -> {
            JsonNode s = json.readTree(body);
            return switch (action) {
                case "reattempt" -> Applied.reattempt(p.path("date").asString(""), p.path("slot").asString("")).test(body);
                case "address" -> p.path("pincode").asString("").equals(s.path("address").path("pincode").asString(""));
                case "payment-mode" -> s.path("payment_mode").asString("").startsWith("PREPAID");
                case "rto" -> s.path("status").asString("").contains("RTO");
                default -> s.path("opted_out").asBoolean(false);
            };
        };
    }

    private void event(UUID id, String event) {
        jdbc.sql("insert into timeline (conversation_id, event) values (?, ?)").params(id, event).update();
    }
}
