package MainServer.services;

import MainServer.models.PlayerSession;
import io.javalin.websocket.WsContext;

import java.util.UUID;

public class SessionManager {

    private final WorldState worldState;

    public SessionManager(WorldState worldState) {
        this.worldState = worldState;
    }

    public String onConnect(WsContext ctx) {
        String playerId = UUID.randomUUID().toString();
        PlayerSession session = new PlayerSession(playerId, ctx);
        worldState.addPlayer(playerId, session);
        ctx.attribute("playerId", playerId);
        System.out.println("[CONNECT] " + playerId + " | Online: " + worldState.getOnlineCount());
        return playerId;
    }

    public String onDisconnect(WsContext ctx) {
        String playerId = ctx.attribute("playerId");
        if (playerId != null && worldState.hasPlayer(playerId)) {
            worldState.removePlayer(playerId);
            System.out.println("[DISCONNECT] " + playerId + " | Online: " + worldState.getOnlineCount());
            return playerId;
        }
        return null;
    }

    public WsContext getContext(String playerId) {
        PlayerSession session = worldState.getPlayer(playerId);
        return session != null ? session.getContext() : null;
    }
}
