package MainServer.services;

import MainServer.models.PlayerSession;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.websocket.WsContext;

import java.util.Map;

public class BroadcastService {

    private static final ObjectMapper mapper = new ObjectMapper();
    private final WorldState worldState;

    public BroadcastService(WorldState worldState) {
        this.worldState = worldState;
    }

    public void sendTo(String playerId, Object message) {
        PlayerSession session = worldState.getPlayer(playerId);
        if (session == null) return;
        WsContext ctx = session.getContext();
        if (ctx == null) return;
        send(ctx, message);
    }

    public void send(WsContext ctx, Object message) {
        try {
            String json = mapper.writeValueAsString(message);
            if (ctx.session.isOpen()) {
                ctx.send(json);
            }
        } catch (Exception e) {
            System.err.println("[SEND] Failed: " + e.getMessage());
        }
    }

    public void broadcast(Object message, String excludePlayerId) {
        String json = serialize(message);
        if (json == null) return;
        int count = 0;
        for (PlayerSession session : worldState.getAllPlayers()) {
            if (excludePlayerId != null && session.getPlayerId().equals(excludePlayerId)) continue;
            WsContext ctx = session.getContext();
            if (ctx.session.isOpen()) {
                ctx.send(json);
                count++;
            }
        }
        System.out.println("[BROADCAST] " + extractType(message) + " \u2192 " + count + " clients (excluded sender)");
    }

    public void broadcastToAll(Object message) {
        String json = serialize(message);
        if (json == null) return;
        int count = 0;
        for (PlayerSession session : worldState.getAllPlayers()) {
            WsContext ctx = session.getContext();
            if (ctx.session.isOpen()) {
                ctx.send(json);
                count++;
            }
        }
        System.out.println("[BROADCAST] " + extractType(message) + " \u2192 " + count + " clients (all)");
    }

    private String serialize(Object message) {
        try {
            return mapper.writeValueAsString(message);
        } catch (Exception e) {
            System.err.println("[BROADCAST] Serialization error: " + e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private String extractType(Object message) {
        if (message instanceof Map) {
            Object type = ((Map<String, Object>) message).get("type");
            return type != null ? type.toString() : "?";
        }
        return "?";
    }
}
