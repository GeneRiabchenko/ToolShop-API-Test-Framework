package io.github.generiabchenko.toolshop.support;

import io.restassured.path.json.JsonPath;

import java.util.ArrayList;
import java.util.List;

/** Parses a finished Server-Sent Events body into events (event name + JSON data). */
public final class SseEvents {

    public record Event(String name, JsonPath data) {
    }

    private SseEvents() {
    }

    public static List<Event> parse(String body) {
        List<Event> events = new ArrayList<>();
        String name = "message";
        StringBuilder data = new StringBuilder();
        for (String line : body.split("\r?\n")) {
            if (line.isEmpty()) {
                if (!data.isEmpty()) {
                    events.add(new Event(name, JsonPath.from(data.toString())));
                }
                name = "message";
                data.setLength(0);
            } else if (line.startsWith("event:")) {
                name = line.substring(6).trim();
            } else if (line.startsWith("data:")) {
                data.append(line.substring(5).trim());
            }
        }
        if (!data.isEmpty()) {
            events.add(new Event(name, JsonPath.from(data.toString())));
        }
        return events;
    }
}
