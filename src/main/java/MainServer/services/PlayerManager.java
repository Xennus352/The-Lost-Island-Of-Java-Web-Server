package MainServer.services;

import MainServer.models.PlayerSession;

public class PlayerManager {

    private final WorldState worldState;

    public PlayerManager(WorldState worldState) {
        this.worldState = worldState;
    }

    public void joinPlayer(String playerId, String characterId, String characterName, double x, double y) {
        PlayerSession session = getValidatedPlayer(playerId);
        if (session == null) return;
        session.setCharacterId(characterId);
        session.setCharacterName(characterName);
        session.setX(x);
        session.setY(y);
    }

    public void updatePosition(String playerId, double x, double y, String direction, boolean running) {
        PlayerSession session = getValidatedPlayer(playerId);
        if (session == null) return;
        session.updatePosition(x, y, direction, running);
    }

    public boolean hasJoined(String playerId) {
        PlayerSession session = worldState.getPlayer(playerId);
        return session != null && session.getCharacterId() != null;
    }

    public boolean exists(String playerId) {
        return worldState.hasPlayer(playerId);
    }

    private PlayerSession getValidatedPlayer(String playerId) {
        if (playerId == null) {
            System.err.println("[PLAYER] Null playerId rejected");
            return null;
        }
        PlayerSession session = worldState.getPlayer(playerId);
        if (session == null) {
            System.err.println("[PLAYER] Missing player: " + playerId);
            return null;
        }
        return session;
    }
}
