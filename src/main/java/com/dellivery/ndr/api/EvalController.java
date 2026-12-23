package com.dellivery.ndr.api;

import com.dellivery.ndr.conversation.Rules;
import com.dellivery.ndr.tms.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/eval/conversations")
@ConditionalOnProperty(name = "eval.enabled", havingValue = "true")
public class EvalController {
    private final JsonMapper json = JsonMapper.builder().build();
    private final ConcurrentHashMap<UUID, Object> locks = new ConcurrentHashMap<>();
    private final JdbcClient jdbc;
    private final String url, secret;

    public EvalController(JdbcClient jdbc,
            @Value("${tms.base-url:https://d2fx6o52qv8n2b.cloudfront.net}") String url,
            @Value("${app.secret:dev-only-secret}") String secret) {
        this.jdbc = jdbc;
        this.url = url;
        this.secret = secret;
    }

    @PostMapping
    public Map<String, Object> start(@RequestBody Map<String, String> in) throws Exception {
        String awb = in.get("awb"), key = in.get("tms_api_key");
        String body = TmsClients.of(url, key).get("/v1/ndr?awb=" + awb);
        if (body == null) throw new IllegalStateException("TMS unavailable");
        String ndrId = json.readTree(body).path("data").path(0).path("ndr_id").asString("");
        if (ndrId.isEmpty()) throw new IllegalArgumentException("Unknown AWB");
        String enc = crypt(Cipher.ENCRYPT_MODE, key);
        jdbc.sql("insert into conversations (id, awb, ndr_id, tenant_key_enc, state) values (?, ?, ?, ?, 'COLLECTING') on conflict do nothing")
            .params(UUID.randomUUID(), awb, ndrId, enc).update();
        UUID id = (UUID) jdbc.sql("select id from conversations where tenant_key_enc = ? and ndr_id = ?")
            .params(enc, ndrId).query().singleRow().get("id");
        String hello = "Hi, we could not deliver your order. Which day (today, tomorrow or day after) and time (morning, afternoon, evening) suits you? Reply STOP to opt out.";
        save(id, "agent", hello);
        return Map.of("conversation_id", id.toString(), "messages", List.of(Map.of("text", hello)));
    }

    @PostMapping("/{id}/messages")
    public Map<String, Object> message(@PathVariable UUID id, @RequestBody Map<String, String> in) throws Exception {
        synchronized (locks.computeIfAbsent(id, k -> new Object())) { // one message at a time
            String text = in.get("text");
            save(id, "customer", text);
            String reply = handle(id, text);
            if (reply == null) return Map.of("messages", List.of());
            save(id, "agent", reply);
            return Map.of("messages", List.of(Map.of("text", reply)));
        }
    }

    private String handle(UUID id, String text) throws Exception {
        var c = jdbc.sql("select awb, tenant_key_enc, state, pending::text as pending, decision_no from conversations where id = ?")
            .param(id).query().singleRow();
        String state = (String) c.get("state");
        if (state.equals("OPTED_OUT")) return null;
        int n = ((Number) c.get("decision_no")).intValue() + 1;
        if (Rules.isStop(text)) {
            state(id, "OPTED_OUT", null);
            write(id, c, n, "opt-out", Map.of(), b -> json.readTree(b).path("opted_out").asBoolean(false));
            return "You will not receive any more messages.";
        }
        if (state.equals("HUMAN")) return null;
        if (state.equals("RESOLVED")) return "Your delivery is already booked.";

        JsonNode pending = json.readTree(c.get("pending") == null ? "{}" : (String) c.get("pending"));
        String date = pending.path("date").asString("");
        String slot = pending.path("slot").asString("");
        if (state.equals("CONFIRMING") && Rules.isYes(text)) {
            var status = write(id, c, n, "reattempt",
                    Map.of("date", date, "slot", slot, "note", id + "-" + n), Applied.reattempt(date, slot));
            if (status == TmsClient.Status.DONE) {
                state(id, "RESOLVED", null);
                return "Done. Delivery is booked for " + date + ", " + slot + ".";
            }
            state(id, "HUMAN", null);
            return "I could not confirm the booking yet. Our team will check and update you.";
        }

        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        Integer offset = Rules.dayOffset(text);
        if (offset != null) date = today.plusDays(offset).toString();
        if (Rules.slot(text) != null) slot = Rules.slot(text);
        if (!date.isEmpty() && !Rules.validDate(LocalDate.parse(date), today)) {
            state(id, "COLLECTING", json.writeValueAsString(Map.of("slot", slot)));
            return "We cannot deliver on that day (no Sunday deliveries). Please choose another day.";
        }
        String next = json.writeValueAsString(Map.of("date", date, "slot", slot));
        if (date.isEmpty() || slot.isEmpty()) {
            state(id, "COLLECTING", next);
            return date.isEmpty() ? "Which day: today, tomorrow or day after?" : "Which time: morning, afternoon or evening?";
        }
        state(id, "CONFIRMING", next);
        return "Shall I book delivery on " + date + " in the " + slot + "? Reply yes to confirm.";
    }

    private TmsClient.Status write(UUID id, Map<String, Object> c, int n, String action,
            Map<String, String> payload, java.util.function.Predicate<String> applied) throws Exception {
        String idem = id + "-" + n;
        String body = json.writeValueAsString(payload);
        jdbc.sql("insert into outbox (idempotency_key, conversation_id, action, payload, status) values (?, ?, ?, cast(? as jsonb), 'pending')")
            .params(idem, id, action, body).update();
        jdbc.sql("update conversations set decision_no = ? where id = ?").params(n, id).update();
        String key = crypt(Cipher.DECRYPT_MODE, (String) c.get("tenant_key_enc"));
        var result = TmsClients.of(url, key).write((String) c.get("awb"), action, body, idem, applied);
        String status = switch (result.status()) {
            case DONE -> "done";
            case UNKNOWN -> "pending";
            default -> "failed";
        };
        jdbc.sql("update outbox set status = ?, attempts = attempts + 1 where idempotency_key = ?")
            .params(status, idem).update();
        jdbc.sql("insert into timeline (conversation_id, event, detail) values (?, ?, cast(? as jsonb))")
            .params(id, action + " " + result.status(), body).update();
        return result.status();
    }

    private void state(UUID id, String state, String pending) {
        jdbc.sql("update conversations set state = ?, pending = cast(? as jsonb) where id = ?")
            .params(state, pending, id).update();
    }

    private void save(UUID id, String sender, String text) {
        jdbc.sql("insert into messages (conversation_id, sender, body) values (?, ?, ?)")
            .params(id, sender, text).update();
    }

    /** AES-GCM. The IV comes from the input, so equal keys encrypt equally (needed for the unique index). */
    private String crypt(int mode, String value) throws Exception {
        var sha = MessageDigest.getInstance("SHA-256");
        var aes = new SecretKeySpec(sha.digest(secret.getBytes(StandardCharsets.UTF_8)), "AES");
        byte[] iv, data;
        if (mode == Cipher.ENCRYPT_MODE) {
            data = value.getBytes(StandardCharsets.UTF_8);
            iv = Arrays.copyOf(sha.digest((secret + value).getBytes(StandardCharsets.UTF_8)), 12);
        } else {
            String[] parts = value.split(":");
            iv = Base64.getDecoder().decode(parts[0]);
            data = Base64.getDecoder().decode(parts[1]);
        }
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, aes, new GCMParameterSpec(128, iv));
        byte[] out = cipher.doFinal(data);
        return mode == Cipher.ENCRYPT_MODE
                ? Base64.getEncoder().encodeToString(iv) + ":" + Base64.getEncoder().encodeToString(out)
                : new String(out, StandardCharsets.UTF_8);
    }
}
