package com.lumengps.navigation;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Server-thread-owned request identities, also used for installed routes and tracking recalculations. */
public final class NavigationRequests {
    public static final class Ticket {
        private final UUID playerId;
        private final String dimension;
        private Ticket(UUID playerId, String dimension) {
            this.playerId = playerId;
            this.dimension = dimension;
        }
        public UUID playerId() { return playerId; }
        public String dimension() { return dimension; }
    }

    private final Map<UUID, Ticket> current = new HashMap<>();

    public Ticket begin(UUID playerId, String dimension) {
        Ticket ticket = new Ticket(Objects.requireNonNull(playerId), Objects.requireNonNull(dimension));
        current.put(playerId, ticket);
        return ticket;
    }

    public boolean isCurrent(Ticket ticket, String dimension) {
        return ticket != null && current.get(ticket.playerId()) == ticket && ticket.dimension().equals(dimension);
    }

    public boolean invalidate(UUID playerId) { return current.remove(playerId) != null; }
    public void clearAll() { current.clear(); }
}
