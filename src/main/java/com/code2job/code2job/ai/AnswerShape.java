package com.code2job.code2job.ai;

import tools.jackson.databind.JsonNode;

import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Describes the JSON we want back in as few words as possible. A full JSON Schema says the
 * same thing in two to three times the tokens, and we pay for those on every request.
 */
final class AnswerShape {

    private final JsonNode root;
    private final Map<String, String> named = new TreeMap<>();

    private AnswerShape(JsonNode root) {
        this.root = root;
    }

    static String of(JsonNode schema) {
        var shape = new AnswerShape(schema);
        String main = shape.type(schema, "");
        return main + shape.named.entrySet().stream()
                .map(e -> "\n" + e.getKey() + " = " + e.getValue()).collect(Collectors.joining());
    }

    private String type(JsonNode node, String indent) {
        if (node.has("$ref")) {
            return reference(node.get("$ref").asString());
        }
        if (node.has("enum")) {
            return StreamSupport.stream(node.get("enum").spliterator(), false)
                    .map(v -> '"' + v.asString() + '"').collect(Collectors.joining("|"));
        }
        if (node.has("properties")) {
            String inner = indent + " ";
            return node.get("properties").properties().stream().map(field -> {
                JsonNode about = field.getValue().get("description");
                return "\n" + inner + field.getKey() + ": " + type(field.getValue(), inner)
                        + (about == null ? "" : " // " + about.asString());
            }).collect(Collectors.joining("", "{", "\n" + indent + "}"));
        }
        if (node.has("items")) {
            return type(node.get("items"), indent) + "[]";
        }
        JsonNode type = node.get("type");
        return type == null ? "any" : type.isArray() ? type.get(0).asString() : type.asString();
    }

    private String reference(String ref) {
        if (ref.equals("#")) {
            return "same shape as above";
        }
        String name = ref.substring(ref.lastIndexOf('/') + 1);
        if (!named.containsKey(name)) {
            named.put(name, "");
            named.put(name, type(root.at(ref.substring(1)), ""));
        }
        return name;
    }
}
