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

    public WebController(JdbcClient jdbc, ConversationService service,
            @Value("${tms.api-key:${TMS_API_KEY:}}") String tmsKey,
            @Value("${ops.password:dev}") String opsKey) {
        this.jdbc = jdbc;
        this.service = service;
        this.tmsKey = tmsKey;
        this.opsKey = opsKey;
    }

    @GetMapping("/chat/shipments")
    public Object shipments() {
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
    public Object list(@RequestHeader("X-Ops-Key") String key, @RequestParam(defaultValue = "") String state) {
        check(key);
        return jdbc.sql("select id, awb, state, language from conversations where ? = '' or state = ? order by (state = 'HUMAN') desc, awb limit 200")
            .params(state, state).query().listOfRows();
    }

    @GetMapping("/ops/conversations/{id}")
    public Object detail(@RequestHeader("X-Ops-Key") String key, @PathVariable UUID id) {
        check(key);
        return Map.of("messages", messages(id), "timeline",
            jdbc.sql("select id, event, created_at from timeline where conversation_id = ? order by id").param(id).query().listOfRows());
    }

    @PostMapping("/ops/conversations/{id}/takeover")
    public void takeover(@RequestHeader("X-Ops-Key") String key, @PathVariable UUID id) {
        check(key);
        jdbc.sql("update conversations set state = 'HUMAN' where id = ? and state <> 'OPTED_OUT'").param(id).update();
        jdbc.sql("insert into timeline (conversation_id, event) values (?, 'human takeover')").param(id).update();
    }

    @PostMapping("/ops/conversations/{id}/reply")
    public void reply(@RequestHeader("X-Ops-Key") String key, @PathVariable UUID id, @RequestBody Map<String, String> in) {
        check(key);
        int sent = jdbc.sql("insert into messages (conversation_id, sender, body) select id, 'human', ? from conversations where id = ? and state = 'HUMAN'")
            .params(in.get("text"), id).update();
        if (sent == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Take over first");
    }

    @GetMapping("/ops/metrics")
    public Object metrics(@RequestHeader("X-Ops-Key") String key) {
        check(key);
        return jdbc.sql("""
            with fixed as (select conversation_id, min(created_at) as at from outbox
              where status = 'done' and action in ('reattempt', 'address', 'payment-mode') group by conversation_id)
            select count(*) as contacted,
              count(*) filter (where c.state = 'RESOLVED') as resolved,
              coalesce(round(100.0 * count(f.conversation_id) / nullif(count(*), 0), 1), 0) as rescued_pct,
              coalesce(round(avg(extract(epoch from f.at - (select min(created_at) from messages m where m.conversation_id = c.id))) / 60, 1), 0) as avg_minutes
            from conversations c left join fixed f on f.conversation_id = c.id
            """).query().singleRow();
    }

    private void check(String key) {
        if (!opsKey.equals(key)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
}
