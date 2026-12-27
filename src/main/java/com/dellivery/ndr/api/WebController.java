package com.dellivery.ndr.api;

import com.dellivery.ndr.conversation.ConversationService;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class WebController {
    private final JdbcClient jdbc;
    private final ConversationService service;
    private final String tmsKey, opsKey;

    // list price of gemini-3.5-flash-lite per million tokens; override when it changes
    @Value("${llm.input-usd-per-million:0.30}") private double inputUsd;
    @Value("${llm.output-usd-per-million:2.50}") private double outputUsd;
    @Value("${llm.usd-inr:96}") private double usdInr;

    public WebController(JdbcClient jdbc, ConversationService service,
            @Value("${tms.api-key:${TMS_API_KEY:}}") String tmsKey,
            @Value("${ops.password:dev}") String opsKey) {
        this.jdbc = jdbc;
        this.service = service;
        this.tmsKey = tmsKey;
        this.opsKey = opsKey;
    }

    @GetMapping("/chat/shipments")
    public Object shipments(@RequestHeader("X-Ops-Key") String key) {
        check(key);
        return jdbc.sql("select awb, payload->>'reason_code' as reason from ndr_events where own order by seen_at desc limit 20").query().listOfRows();
    }

    @PostMapping("/chat/start")
    public Object start(@RequestBody Map<String, String> in) throws Exception {
        return service.start(Map.of("awb", in.get("awb"), "tms_api_key", tmsKey));
    }

    @PostMapping("/chat/{id}/messages")
    public Object send(@PathVariable UUID id, @RequestBody Map<String, String> in) throws Exception {
        return service.message(id, in);
    }

    @GetMapping("/chat/{id}/messages")
    public Object messages(@PathVariable UUID id) {
        return jdbc.sql("select id, sender, body from messages where conversation_id = ? order by id").param(id).query().listOfRows();
    }

    @GetMapping("/ops/conversations")
    public Object list(@RequestHeader("X-Ops-Key") String key, @RequestParam(defaultValue = "") String state,
            @RequestParam(defaultValue = "") String reason, @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String disputed) {
        check(key);
        // triage: cases waiting for a person first, then the most money at risk
        return jdbc.sql("""
            select c.id, c.awb, c.state, c.language, e.payload->>'reason_code' as reason, e.payload->>'brand' as brand, e.payload->'customer'->>'name' as name,
              e.payload->>'cod_amount' as cod, e.payload->>'attempt_no' as attempt,
              c.disputed_at is not null as disputed, e.payload->>'courier_remark' as remark
            from conversations c left join ndr_events e on e.ndr_id = c.ndr_id
            where (? = '' or c.state = ?) and (? = '' or e.payload->>'reason_code' = ?) and (? = '' or c.awb ilike '%' || ? || '%')
              and (? = '' or c.disputed_at is not null)
            order by (c.state = 'HUMAN') desc, coalesce((e.payload->>'attempt_no')::int, 0) desc,
              coalesce((e.payload->>'cod_amount')::numeric, 0) desc, c.awb limit 200
            """).params(state, state, reason, reason, q, q, disputed).query().listOfRows();
    }

    @GetMapping("/ops/conversations/{id}")
    public Object detail(@RequestHeader("X-Ops-Key") String key, @PathVariable UUID id) {
        check(key);
        return Map.of("messages", messages(id), "timeline",
            jdbc.sql("select id, event, created_at from timeline where conversation_id = ? order by id").param(id).query().listOfRows(),
            "ai", jdbc.sql("select id, sent, result from ai_log where conversation_id = ? order by id").param(id).query().listOfRows(),
            "writes", jdbc.sql("select idempotency_key as key, action, status, attempts, payload::text as payload from outbox where conversation_id = ? order by created_at").param(id).query().listOfRows());
    }

    @PostMapping("/ops/conversations/{id}/takeover")
    public void takeover(@RequestHeader("X-Ops-Key") String key, @PathVariable UUID id) {
        check(key);
        service.takeover(id);
    }

    @PostMapping("/ops/conversations/{id}/resume")
    public void resume(@RequestHeader("X-Ops-Key") String key, @PathVariable UUID id) {
        check(key);
        service.resume(id);
    }

    @PostMapping("/ops/conversations/{id}/close")
    public void close(@RequestHeader("X-Ops-Key") String key, @PathVariable UUID id) {
        check(key);
        service.close(id);
    }

    @PostMapping("/ops/conversations/{id}/reply")
    public void reply(@RequestHeader("X-Ops-Key") String key, @PathVariable UUID id, @RequestBody Map<String, String> in) {
        check(key);
        int sent = jdbc.sql("insert into messages (conversation_id, sender, body) select id, 'human', ? from conversations where id = ? and state = 'HUMAN'")
            .params(in.get("text"), id).update();
        if (sent == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Take over first");
    }

    /** Handed-over chats that nobody has answered since the customer last wrote. */
    @GetMapping("/ops/attention")
    public Object attention(@RequestHeader("X-Ops-Key") String key) {
        check(key);
        return jdbc.sql("""
            select c.id, c.awb, c.state, e.payload->>'brand' as brand, e.payload->'customer'->>'name' as name,
              c.disputed_at is not null as disputed, e.payload->>'courier_remark' as remark,
              exists (select 1 from timeline t where t.conversation_id = c.id and t.event = 'customer asked for a person') as asked,
              floor(extract(epoch from now() - m.created_at) / 60) as minutes,
              count(*) over () as total
            from conversations c
            left join ndr_events e on e.ndr_id = c.ndr_id
            join lateral (select sender, created_at from messages where conversation_id = c.id order by id desc limit 1) m on true
            where c.state = 'HUMAN' and m.sender <> 'human'
              and not exists (select 1 from messages h where h.conversation_id = c.id and h.sender = 'human'
                  and h.id > coalesce((select max(id) from messages x where x.conversation_id = c.id and x.sender = 'customer'), 0))
            order by asked desc, m.created_at limit 50
            """).query().listOfRows();
    }

    @GetMapping("/ops/metrics")
    public Object metrics(@RequestHeader("X-Ops-Key") String key) {
        check(key);
        var row = new LinkedHashMap<String, Object>(jdbc.sql("""
            with booked as (select conversation_id, min(created_at) as at from outbox
              where status = 'done' and action in ('reattempt', 'payment-mode') group by conversation_id)
            select count(*) as contacted,
              count(*) filter (where exists (select 1 from messages m where m.conversation_id = c.id and m.sender = 'customer')) as replied,
              count(*) filter (where exists (select 1 from outbox o where o.conversation_id = c.id)) as confirmed,
              count(b.conversation_id) as booked,
              count(*) filter (where c.state = 'HUMAN') as waiting,
              count(*) filter (where c.state = 'OPTED_OUT') as opted_out,
              coalesce(round(100.0 * count(b.conversation_id) / nullif(count(*), 0), 1), 0) as rescued_pct,
              coalesce(round(avg(extract(epoch from b.at - (select min(created_at) from messages m where m.conversation_id = c.id))) / 60, 1), 0) as avg_minutes
            from conversations c left join booked b on b.conversation_id = c.id
            """).query().singleRow());
        var use = jdbc.sql("""
            select coalesce(sum(input_tokens), 0) as input, coalesce(sum(output_tokens), 0) as output,
              coalesce(sum(calls), 0) as calls,
              (select count(*) from messages where sender = 'customer') as customer_messages
            from llm_usage
            """).query().singleRow();
        double inr = (num(use, "input") * inputUsd + num(use, "output") * outputUsd) / 1_000_000 * usdInr;
        double booked = num(row, "booked"), messages = num(use, "customer_messages");
        row.put("llm_cost_inr", Math.round(inr * 100) / 100.0);
        row.put("cost_per_rescue_inr", booked == 0 ? null : Math.round(inr / booked * 1000) / 1000.0);
        row.put("no_llm_pct", messages == 0 ? 100 : Math.max(0, Math.round(100 - 100 * num(use, "calls") / messages)));
        return row;
    }

    private static double num(Map<String, Object> row, String name) {
        return ((Number) row.get(name)).doubleValue();
    }

    private void check(String key) {
        if (!opsKey.equals(key)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
}
