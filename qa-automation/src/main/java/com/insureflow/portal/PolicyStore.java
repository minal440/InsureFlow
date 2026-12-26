package com.insureflow.portal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** In-memory policy repository. reset() restores the seed data so every test starts clean. */
public final class PolicyStore {

    public static final Set<String> TYPES = Set.of("MOTOR", "HEALTH", "TRAVEL");

    public record Policy(String id, String holder, String type, double premium, String status) {
        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("holder", holder);
            m.put("type", type);
            m.put("premium", premium);
            m.put("status", status);
            return m;
        }
    }

    private final Map<String, Policy> policies = new LinkedHashMap<>();
    private int nextId;

    public PolicyStore() {
        reset();
    }

    public synchronized void reset() {
        policies.clear();
        nextId = 1001;
        add("Asha Patil", "MOTOR", 12500);
        add("Rahul Mehta", "HEALTH", 18000);
        add("Neha Joshi", "TRAVEL", 2400);
    }

    public synchronized List<Policy> all() {
        return new ArrayList<>(policies.values());
    }

    public synchronized Optional<Policy> find(String id) {
        return Optional.ofNullable(policies.get(id));
    }

    public synchronized Policy add(String holder, String type, double premium) {
        String id = "P" + nextId++;
        Policy p = new Policy(id, holder.trim(), type, premium, "ACTIVE");
        policies.put(id, p);
        return p;
    }

    public synchronized boolean delete(String id) {
        return policies.remove(id) != null;
    }

    /** Returns every validation error for a create request; an empty list means it is valid. */
    public static List<String> validate(Map<String, Object> body) {
        List<String> errors = new ArrayList<>();
        Object holder = body.get("holder");
        if (!(holder instanceof String h) || h.isBlank()) {
            errors.add("holder is required");
        } else if (h.trim().length() > 60) {
            errors.add("holder must be at most 60 characters");
        }
        Object type = body.get("type");
        if (!(type instanceof String t) || !TYPES.contains(t)) {
            errors.add("type must be MOTOR, HEALTH or TRAVEL");
        }
        Object premium = body.get("premium");
        if (!(premium instanceof Double d) || d <= 0) {
            errors.add("premium must be a number greater than 0");
        } else if (d > 10_000_000) {
            errors.add("premium must not exceed 10000000");
        }
        return errors;
    }
}
