package com.dellivery.ndr.conversation;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Per-brand tone, allowed actions and languages, read from brands.json. */
public final class Brands {
    private static final JsonNode ALL = load();
    private Brands() {}

    private static JsonNode load() {
        try (InputStream in = Brands.class.getResourceAsStream("/brands.json")) {
            return JsonMapper.builder().build().readTree(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("brands.json is missing or invalid", e);
        }
    }

    private static JsonNode setting(String brand, String name) {
        JsonNode own = ALL.path(brand);
        return own.has(name) ? own.path(name) : ALL.path("default").path(name);
    }

    private static boolean contains(JsonNode list, String value) {
        for (JsonNode n : list) if (n.asString("").equals(value)) return true;
        return false;
    }

    public static boolean allows(String brand, String action) {
        return contains(setting(brand, "actions"), action);
    }

    /** The reply language, or English if the brand does not support it. */
    public static String language(String brand, String lang) {
        return contains(setting(brand, "languages"), lang) ? lang : "en";
    }

    /** Names the brand in front of the first message. */
    public static String opener(String brand, String lang, String text) {
        if (brand.isEmpty()) return text;
        boolean formal = setting(brand, "tone").asString("friendly").equals("formal");
        String intro = switch (lang) {
            case "hi" -> brand + (formal ? " की ओर से सादर संदेश। " : " डिलीवरी टीम से। ");
            case "ta" -> brand + (formal ? " சார்பாக வணக்கம். " : " டெலிவரி குழு. ");
            default -> formal ? "Message on behalf of " + brand + ". " : brand + " delivery team here. ";
        };
        return intro + text;
    }
}
