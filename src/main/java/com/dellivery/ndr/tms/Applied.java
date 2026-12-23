package com.dellivery.ndr.tms;

import java.util.function.Predicate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Checks that the TMS really shows what we asked for. */
public final class Applied {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private Applied() {}

    public static Predicate<String> reattempt(String date, String slot) {
        return body -> {
            JsonNode next = JSON.readTree(body).path("next_attempt");
            return date.equals(next.path("date").asString(""))
                    && slot.equals(next.path("slot").asString(""));
        };
    }
}
