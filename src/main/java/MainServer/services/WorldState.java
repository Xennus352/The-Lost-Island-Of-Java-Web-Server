package MainServer.services;

import MainServer.models.PlayerSession;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class WorldState {

    private final ConcurrentHashMap<String, PlayerSession> players = new ConcurrentHashMap<>();

    public PlayerSession addPlayer(String playerId, PlayerSession session) {
        return players.put(playerId, session);
    }

    public PlayerSession removePlayer(String playerId) {
        return players.remove(playerId);
    }

    public PlayerSession getPlayer(String playerId) {
        return players.get(playerId);
    }

    public boolean hasPlayer(String playerId) {
        return players.containsKey(playerId);
    }

    public Collection<PlayerSession> getAllPlayers() {
        return players.values();
    }

    public int getOnlineCount() {
        return players.size();
    }

    public List<Map<String, Object>> getJoinedPlayerStates(String excludePlayerId) {
        List<Map<String, Object>> states = new ArrayList<>();
        for (PlayerSession ps : players.values()) {
            if (!ps.getPlayerId().equals(excludePlayerId) && ps.getCharacterId() != null) {
                states.add(ps.toStateMap());
            }
        }
        return states;
    }

    public List<Map<String, Object>> getAllJoinedPlayerStates() {
        List<Map<String, Object>> states = new ArrayList<>();
        for (PlayerSession ps : players.values()) {
            if (ps.getCharacterId() != null) {
                states.add(ps.toStateMap());
            }
        }
        return states;
    }
}
