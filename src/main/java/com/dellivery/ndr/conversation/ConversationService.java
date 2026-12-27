package com.dellivery.ndr.conversation;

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

@org.springframework.stereotype.Service
public class ConversationService {
    private final JsonMapper json = JsonMapper.builder().build();
    private final ConcurrentHashMap<UUID, Object> locks = new ConcurrentHashMap<>();
    private final JdbcClient jdbc;
    private final String url, secret;

    public ConversationService(JdbcClient jdbc,
            @Value("${tms.base-url:https://d2fx6o52qv8n2b.cloudfront.net}") String url,
            @Value("${app.secret:dev-only-secret}") String secret) {
        this.jdbc = jdbc;
        this.url = url;
        this.secret = secret;
    }

    public Map<String, Object> start(Map<String, String> in) throws Exception {
        // auto-start and a customer opening the link must not both greet
        synchronized (locks.computeIfAbsent(UUID.nameUUIDFromBytes(String.valueOf(in.get("awb")).getBytes(StandardCharsets.UTF_8)), k -> new Object())) {
            return open(in);
        }
    }

    private Map<String, Object> open(Map<String, String> in) throws Exception {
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
        String pref = json.readTree(body).path("data").path(0).path("customer").path("preferred_language").asString(""); String brand = json.readTree(body).path("data").path(0).path("brand").asString(""); String hello = Brands.opener(brand, pref, withoutGreeting(Openers.hello(json.readTree(body).path("data").path(0).path("reason_code").asString(""), pref))); JsonNode ev = json.readTree(body).path("data").path(0); jdbc.sql("insert into ndr_events (ndr_id, awb, payload) values (?, ?, cast(? as jsonb)) on conflict (ndr_id) do nothing").params(ndrId, awb, ev.toString()).update(); jdbc.sql("update conversations set language = ? where id = ?").params(pref.isEmpty() ? "en" : pref, id).update();
        if (optedOut(id)) {
            state(id, "OPTED_OUT", null);
            return Map.of("conversation_id", id.toString(), "messages", List.of());
        }
        // the recipient on the order, never a name typed in the chat
        String first = json.readTree(body).path("data").path(0).path("customer").path("name").asString("").trim().split(" ")[0];
        if (!first.isEmpty()) hello = switch (pref) {
            case "hi" -> "नमस्ते " + first + " जी। ";
            case "ta" -> "வணக்கம் " + first + ". ";
            case "hinglish" -> "Namaste " + first + " ji. ";
            default -> "Hi " + first + ". ";
        } + hello;
        if (jdbc.sql("select count(*) from messages where conversation_id = ?").param(id).query(Integer.class).single() == 0) save(id, "agent", hello);
        return Map.of("conversation_id", id.toString(), "messages", List.of(Map.of("text", hello)));
    }

    public Map<String, Object> message(UUID id, Map<String, String> in) throws Exception {
        synchronized (locks.computeIfAbsent(id, k -> new Object())) { // one message at a time
            String text = in.get("text");
            save(id, "customer", text);
            // recorded for the desk only: the reply and any TMS write are unaffected
            if (Dispute.claimed(text) && jdbc.sql("update conversations set disputed_at = now() where id = ? and disputed_at is null")
                    .param(id).update() > 0)
                jdbc.sql("insert into timeline (conversation_id, event) values (?, 'customer disputes the delivery attempt')")
                        .param(id).update();
            com.dellivery.ndr.llm.Usage.take();
            String reply = handle(id, text);
            int[] used = com.dellivery.ndr.llm.Usage.take();
            if (used[2] > 0) jdbc.sql("insert into llm_usage (conversation_id, input_tokens, output_tokens, calls) values (?, ?, ?, ?)")
                    .params(id, used[0], used[1], used[2]).update();
            if (reply == null) return Map.of("messages", List.of());
            save(id, "agent", reply);
            return Map.of("messages", List.of(Map.of("text", reply)));
        }
    }

       private String handle(UUID id, String text) throws Exception {
        var c = jdbc.sql("select id, awb, tenant_key_enc, state, pending::text as pending, decision_no, language from conversations where id = ?")
            .param(id).query().singleRow();
        String state = (String) c.get("state");
        if (state.equals("OPTED_OUT")) return null;
        String brand = brandOf((String) c.get("awb"));
        String lang = Brands.language(brand, Replies.detect(text, (String) c.get("language")));
        jdbc.sql("update conversations set language = ? where id = ?").params(lang, id).update();
        int n = ((Number) c.get("decision_no")).intValue() + 1;
        if (Rules.isStop(text)) {
            state(id, "OPTED_OUT", null);
            write(id, c, n, "opt-out", Map.of(), b -> json.readTree(b).path("opted_out").asBoolean(false));
            return Replies.get("STOPPED", lang);
        }
        if (optedOut(id)) return null;
        if (!state.equals("HUMAN") && Rules.wantsPerson(text)) {
            // the button sends English; keep the language the customer was already using
            if (text.equals("Talk to a person")) lang = Brands.language(brand, c.get("language") == null ? "en" : (String) c.get("language"));
            jdbc.sql("update conversations set language = ? where id = ?").params(lang, id).update();
            state(id, "HUMAN", null);
            jdbc.sql("insert into timeline (conversation_id, event) values (?, 'customer asked for a person')").param(id).update();
            return Fallback.get("PERSON", lang);
        }
        if (state.equals("CLOSED")) return null;
        if (state.equals("HUMAN")) {
            String ack = Fallback.get("WAITING", lang);
            int quiet = jdbc.sql("select count(*) from messages where conversation_id = ? and (sender = 'human' or body = ?)")
                    .params(id, ack).query(Integer.class).single();
            return quiet == 0 ? ack : null;
        }

        JsonNode p = json.readTree(c.get("pending") == null ? "{}" : (String) c.get("pending"));
        boolean askedAddress = p.path("action").asString("").equals("address");
        boolean actionable = Rules.request(text) != null || Rules.slot(text) != null || Rules.dayOffset(text) != null;
        if (Rules.isAbuse(text) && !actionable) { state(id, "CLOSED", null); return Texts.get("CLOSE", lang); }
        if (state.equals("RESOLVED") && (Rules.isYes(text) || Rules.isThanks(text))) return Fallback.get("ALL_SET", lang);
        if (Rules.isGreeting(text)) return Fallback.get("GREETING", lang);
        if (state.equals("CONFIRMING") && Rules.isYes(text)) return execute(id, c, n, p, lang);
        if (state.equals("CONFIRMING") && Rules.isNo(text)) {
            ask(id, "COLLECTING", Map.of());
            return Fallback.get("DECLINED", lang);
        }
        if (askedAddress && Rules.isYes(text)) return Texts.get("ASK_ADDR", lang);

        // "evening, at the office tower" is a time, not an address: with no number and no address asked for, read it as a time
        boolean onlyTiming = !askedAddress && !text.matches("(?s).*\\p{Nd}{3}.*")
                && (Rules.dayOffset(text) != null || Rules.slot(text) != null);
        if (!onlyTiming && com.dellivery.ndr.llm.PiiGuard.safe(text, null) == null) return address(id, c, p, text, lang);
        if (text.matches("(?s).*(?<!\\d)\\d{5}(?!\\d).*")) return Texts.get("BAD_PIN", lang);

        // true while an address-problem order has no corrected address yet
        boolean addressOpen = jdbc.sql("""
                select count(*) from ndr_events e where e.awb = ? and e.payload->>'reason_code' = 'ADDRESS_ISSUE'
                  and not exists (select 1 from outbox o where o.conversation_id = ? and o.action = 'address' and o.status = 'done')
                """).params(c.get("awb"), id).query(Integer.class).single() > 0;

        Integer offset = Rules.dayOffset(text);
        if (offset == null) offset = Rules.weekdayOffset(text, LocalDate.now(ZoneId.of("Asia/Kolkata")));
        if (offset == null) offset = Rules.dateOffset(text, LocalDate.now(ZoneId.of("Asia/Kolkata")));
        String newSlot = Rules.slot(text);
        if (offset != null || newSlot != null) {
            String day = offset == null ? null : LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(offset).toString();
            return book(id, p, day, newSlot, addressOpen, askedAddress, lang);
        }

                // A question about money is answered, never treated as a payment change.
        if (Rules.request(text) == null && text.matches("(?isu).*(how much|amount|price|kitna|kitne|\u0915\u093F\u0924\u0928|\u0B8E\u0BB5\u0BCD\u0BB5\u0BB3\u0BB5\u0BC1).*")) {
            String reply = answer(c, text, lang);
            return reply != null ? reply : Fallback.get("MENU", lang);
        }
        String asked = Rules.request(text);
        if ("prepaid".equals(asked)) { return confirm(id, brand, "prepaid", "CONFIRM_PREPAID", lang); }
        if ("rto".equals(asked)) { return confirm(id, brand, "rto", "CONFIRM_RTO", lang); }

        // Possible address text stays on our server: never pass it to the model.
        boolean digit = text.matches("(?s).*\\p{Nd}.*");
        boolean street = text.matches("(?isu).*\\b(rd|st|main|phase|gali|mohalla|village|enclave|marg)\\b.*");
        if ((digit && (addressOpen || askedAddress || street)) || (askedAddress && text.contains(","))) {
            if (!askedAddress) ask(id, "COLLECTING", Map.of("action", "address"));
            return Texts.get("ASK_ADDR", lang);
        }

        String key = System.getenv("GEMINI_API_KEY");
        var reading = new com.dellivery.ndr.llm.GeminiExtractor.Reading(com.dellivery.ndr.llm.GeminiExtractor.Intent.UNCLEAR, null, null, null);
        if (key != null && !key.isBlank()) {
            reading = new com.dellivery.ndr.llm.GeminiExtractor(key, "gemini-3.5-flash-lite").read(text,
                    jdbc.sql("select payload->'customer'->>'name' from ndr_events where awb = ? limit 1").param(c.get("awb")).query(String.class).optional().orElse(null),
                    LocalDate.now(ZoneId.of("Asia/Kolkata")));
            if (reading.sent() != null) aiLog(id, reading.sent(), reading.intent() + " " + reading.date() + " " + reading.slot());
        }
        var intent = reading.intent();
        switch (intent) {
            case REATTEMPT -> {
                if (reading.date() != null || reading.slot() != null)
                    return book(id, p, reading.date(), reading.slot(), addressOpen, askedAddress, lang);
                ask(id, "COLLECTING", Map.of("action", "reattempt"));
                return Replies.get("ASK_DAY", lang);
            }
            case PREPAID -> { return confirm(id, brand, "prepaid", "CONFIRM_PREPAID", lang); }
            case REFUSE -> { return confirm(id, brand, "rto", "CONFIRM_RTO", lang); }
            case ADDRESS -> { ask(id, "COLLECTING", Map.of("action", "address")); return Texts.get("ASK_ADDR", lang); }
            case ABUSE -> { state(id, "CLOSED", null); return Texts.get("CLOSE", lang); }
            case DISCOUNT -> { ask(id, "COLLECTING", Map.of()); return Texts.get("NO_PROMISE", lang); }
            default -> {
                String answer = answer(c, text, lang);
                if (answer != null) return answer;
                if (p.has("unclear")) { state(id, "HUMAN", null); return Fallback.get("HANDOFF", lang); }
                ask(id, state, Map.of("action", p.path("action").asString(""), "date", p.path("date").asString(""),
                        "slot", p.path("slot").asString(""), "line1", p.path("line1").asString(""),
                        "landmark", p.path("landmark").asString(""), "city", p.path("city").asString(""),
                        "pincode", p.path("pincode").asString(""), "unclear", "1"));
                return Fallback.get("MENU", lang);
            }
        }
    }

    /** The only path to a re-attempt proposal, whether rules or the model read the reply. */
    private String book(UUID id, JsonNode p, String newDate, String newSlot, boolean addressOpen, boolean askedAddress,
            String lang) throws Exception {
            if (addressOpen) {
                if (!askedAddress) ask(id, "COLLECTING", Map.of("action", "address"));
                return Texts.get("ASK_ADDR", lang);
            }
            LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
            String date = newDate != null ? newDate : p.path("date").asString("");
            String slot = newSlot != null ? newSlot : p.path("slot").asString("");
            if (!date.isEmpty() && !Rules.validDate(LocalDate.parse(date), today)) {
                ask(id, "COLLECTING", Map.of("slot", slot));
                                var open = new ArrayList<String>();
                for (int i = 0; i <= 3; i++) {
                    LocalDate d = today.plusDays(i);
                    if (Rules.validDate(d, today)) open.add(d.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) + " " + d);
                }
                return Replies.get("BAD_DAY", lang) + " " + String.join(", ", open);
            }
            var next = Map.of("action", "reattempt", "date", date, "slot", slot);
            if (date.isEmpty() || slot.isEmpty()) {
                ask(id, "COLLECTING", next);
                return Replies.get(date.isEmpty() ? "ASK_DAY" : "ASK_TIME", lang);
            }
            if (Rules.slotPassed(LocalDate.parse(date), slot, java.time.LocalDateTime.now(ZoneId.of("Asia/Kolkata")))) {
                ask(id, "COLLECTING", Map.of("action", "reattempt", "date", "", "slot", slot));
                return Fallback.get("SLOT_OVER", lang);
            }
            ask(id, "CONFIRMING", next);
            return Replies.get("CONFIRM", lang, spoken(date, lang), slot);
    }

    static String withoutGreeting(String text) {
        String rest = text.replaceFirst("^(Hi|Hello|नमस्ते|வணக்கம்)[,!.।]\\s*", "");
        return rest.isEmpty() ? text : Character.toUpperCase(rest.charAt(0)) + rest.substring(1);
    }

    /** "Monday 28 December" in the customer's language; the TMS still gets the ISO date. */
    static String spoken(String date, String lang) {
        return LocalDate.parse(date).format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM",
                Locale.forLanguageTag(lang.equals("hinglish") ? "en" : lang)));
    }

    private void aiLog(UUID id, String sent, String result) {
        jdbc.sql("insert into ai_log (conversation_id, sent, result) values (?, ?, ?)").params(id, sent, result).update();
    }

    private String brandOf(String awb) {
        return jdbc.sql("select payload->>'brand' from ndr_events where awb = ? limit 1").param(awb)
                .query(String.class).optional().orElse("");
    }

    /** Asks for confirmation, or hands over if this brand does not allow the action. */
    private String confirm(UUID id, String brand, String action, String text, String lang) {
        if (!Brands.allows(brand, action)) {
            state(id, "HUMAN", null);
            return Fallback.get("HANDOFF", lang);
        }
        ask(id, "CONFIRMING", Map.of("action", action));
        return Texts.get(text, lang);
    }

    /** The desk ends a chat. Nothing is written to the TMS. */
    public void close(UUID id) {
        synchronized (locks.computeIfAbsent(id, k -> new Object())) {
            var rows = jdbc.sql("update conversations set state = 'CLOSED', pending = null where id = ? and state not in ('CLOSED', 'OPTED_OUT') returning language")
                    .param(id).query().listOfRows();
            if (rows.isEmpty()) return;
            save(id, "agent", Fallback.get("CLOSED_BY_DESK", String.valueOf(rows.get(0).get("language"))));
            jdbc.sql("insert into timeline (conversation_id, event) values (?, 'closed by desk')").param(id).update();
        }
    }

    /** Gives a taken-over or handed-off conversation back to the agent. */
    public void resume(UUID id) {
        synchronized (locks.computeIfAbsent(id, k -> new Object())) {
            jdbc.sql("update conversations set state = 'COLLECTING', pending = null where id = ? and state = 'HUMAN'").param(id).update();
            jdbc.sql("insert into timeline (conversation_id, event) values (?, 'returned to agent')").param(id).update();
        }
    }

    /** True if this phone opted out in any conversation of the same tenant key. */
    private boolean optedOut(UUID id) {
        return jdbc.sql("""
                select count(*) from conversations c
                join ndr_events mine on mine.ndr_id = c.ndr_id
                join ndr_events other on other.payload->'customer'->>'phone' = mine.payload->'customer'->>'phone'
                join conversations o on o.ndr_id = other.ndr_id and o.tenant_key_enc = c.tenant_key_enc
                where c.id = ? and o.state = 'OPTED_OUT'
                """).param(id).query(Integer.class).single() > 0;
    }

    /** Waits for any message being handled, so its state change cannot overwrite the takeover. */
    public void takeover(UUID id) {
        synchronized (locks.computeIfAbsent(id, k -> new Object())) {
            jdbc.sql("update conversations set state = 'HUMAN' where id = ? and state <> 'OPTED_OUT'").param(id).update();
            jdbc.sql("insert into timeline (conversation_id, event) values (?, 'human takeover')").param(id).update();
        }
    }

    private String address(UUID id, Map<String, Object> c, JsonNode p, String text, String lang) throws Exception {
        var a = AddressParser.parse(text);
        String line1 = a.line1().isEmpty() ? p.path("line1").asString("") : a.line1();
        String landmark = a.line1().isEmpty() ? p.path("landmark").asString("") : a.landmark();
        var next = new HashMap<String, String>(Map.of("action", "address", "line1", line1,
                "landmark", landmark, "pincode", a.pincode()));
        if (a.pincode().isEmpty() || line1.isEmpty()) {
            ask(id, "COLLECTING", next);
            if (!a.pincode().isEmpty()) return Texts.get("ASK_ADDR", lang);
            // only call a pincode wrong if the customer actually typed one
            return text.matches("(?s).*\\p{Nd}{5,}.*") ? Texts.get("BAD_PIN", lang) : Fallback.get("NEED_PIN", lang);
        }
        var tms = TmsClients.of(url, crypt(Cipher.DECRYPT_MODE, (String) c.get("tenant_key_enc")));
        String pin = tms.get("/v1/pincodes/" + a.pincode());
        if (pin != null && !json.readTree(pin).path("serviceable").asBoolean(true)) {
            ask(id, "COLLECTING", next);
            return Texts.get("BAD_PIN", lang);
        }
        String city = pin == null ? "" : json.readTree(pin).path("city").asString("");
        if (city.isEmpty()) {
            String shipment = tms.get("/v1/shipments/" + c.get("awb"));
            if (shipment != null) city = json.readTree(shipment).path("address").path("city").asString("");
        }
        next.put("city", city);
        ask(id, "CONFIRMING", next);
        return String.format(Texts.get("CONFIRM_ADDR", lang), line1 + (landmark.isEmpty() ? "" : ", " + landmark) + ", " + a.pincode());
    }

    private String execute(UUID id, Map<String, Object> c, int n, JsonNode p, String lang) throws Exception {
        String action = p.path("action").asString("");
        String date = p.path("date").asString(""), slot = p.path("slot").asString("");
        String pin = p.path("pincode").asString("");
        if (!Brands.allows(brandOf((String) c.get("awb")), action)) {
            state(id, "HUMAN", null);
            return Fallback.get("HANDOFF", lang);
        }
        if (action.equals("reattempt") && !Rules.stillBookable(LocalDate.parse(date), slot,
                java.time.LocalDateTime.now(ZoneId.of("Asia/Kolkata")))) {
            ask(id, "COLLECTING", Map.of("action", "reattempt"));
            return Fallback.get("EXPIRED", lang);
        }
        var status = switch (action) {
            case "reattempt" -> write(id, c, n, "reattempt",
                    Map.of("date", date, "slot", slot, "note", id + "-" + n), Applied.reattempt(date, slot));
            case "address" -> write(id, c, n, "address",
                    Map.of("line1", p.path("line1").asString(""), "landmark", p.path("landmark").asString(""),
                           "city", p.path("city").asString(""), "pincode", pin),
                    b -> pin.equals(json.readTree(b).path("address").path("pincode").asString("")));
            case "prepaid" -> write(id, c, n, "payment-mode", Map.of("mode", "prepaid"),
                    b -> json.readTree(b).path("payment_mode").asString("").startsWith("PREPAID"));
            case "rto" -> write(id, c, n, "rto", Map.of("reason", "Customer refused"),
                    b -> json.readTree(b).path("status").asString("").contains("RTO"));
            default -> TmsClient.Status.REJECTED;
        };
        if (status != TmsClient.Status.DONE) {
            state(id, "HUMAN", null);
            return Replies.get("DESK", lang);
        }
        state(id, "RESOLVED", null);
        return switch (action) {
            case "reattempt" -> Replies.get("DONE", lang, spoken(date, lang), slot);
            case "address" -> Texts.get("DONE_ADDR", lang) + " " + Replies.get("ASK_DAY", lang);
            case "prepaid" -> Texts.get("DONE_PREPAID", lang) + " " + paymentLink(c);
            default -> Texts.get("DONE_RTO", lang);
        };
    }

    private String paymentLink(Map<String, Object> c) throws Exception { String b = TmsClients.of(url, crypt(Cipher.DECRYPT_MODE, (String) c.get("tenant_key_enc"))).get("/v1/shipments/" + c.get("awb")); return b == null ? "" : json.readTree(b).path("payment_link").asString(""); } private String answer(Map<String, Object> c, String text, String lang) throws Exception {
        String key = System.getenv("GEMINI_API_KEY");
        if (key == null || key.isBlank()) return null;
        var rows = jdbc.sql("select (payload - 'customer' - 'address')::text as facts, payload->'customer'->>'name' as name from ndr_events where awb = ? limit 1")
                .param(c.get("awb")).query().listOfRows();
        if (rows.isEmpty()) return null;
        String safe = com.dellivery.ndr.llm.PiiGuard.safe(text, (String) rows.get(0).get("name"));
        if (safe == null) return null;
        String facts = (String) rows.get(0).get("facts");
        String shipment = TmsClients.of(url, crypt(Cipher.DECRYPT_MODE, (String) c.get("tenant_key_enc"))).get("/v1/shipments/" + c.get("awb"));
        if (shipment != null) {
            JsonNode s = json.readTree(shipment);
            facts += " CURRENT status=" + s.path("status").asString("") + " payment=" + s.path("payment_mode").asString("")
                    + " next_attempt=" + s.path("next_attempt").toString();
        }
        String language = switch (lang) { case "hi" -> "Hindi"; case "ta" -> "Tamil"; case "hinglish" -> "Hinglish"; default -> "English"; };
        String reply = new com.dellivery.ndr.llm.Answerer().reply(key, safe, facts, language);
        aiLog((UUID) c.get("id"), safe, reply == null ? "no safe answer" : "answered");
        return reply;
    }

    private void ask(UUID id, String state, Map<String, String> pending) {
        state(id, state, json.writeValueAsString(pending));
    }

    private TmsClient.Status write(UUID id, Map<String, Object> c, int n, String action,
            Map<String, String> payload, java.util.function.Predicate<String> applied) throws Exception {
        String idem = id + "-" + n;
        String body = json.writeValueAsString(payload);
        // Claim the number first: a crash here only skips a number, it never strands a saved write.
        jdbc.sql("update conversations set decision_no = ? where id = ?").params(n, id).update();
        jdbc.sql("insert into outbox (idempotency_key, conversation_id, action, payload, status) values (?, ?, ?, cast(? as jsonb), 'pending')")
        .params(idem, id, action, body).update();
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
    String crypt(int mode, String value) throws Exception {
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
