package MainServer.services;

import MainServer.models.PlayerSession;
import MainServer.models.PlayerState;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class WorldState {

    private final ConcurrentHashMap<String, PlayerSession> players = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, PlayerState> playerStates = new ConcurrentHashMap<>();

    public PlayerSession addPlayer(String playerId, PlayerSession session) {
        return players.put(playerId, session);
    }

    public PlayerSession removePlayer(String playerId) {
        playerStates.remove(playerId);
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

    public void addPlayerState(PlayerState state) {
        playerStates.put(state.getPlayerId(), state);
    }

    public PlayerState getPlayerState(String playerId) {
        return playerStates.get(playerId);
    }

    public Collection<PlayerState> getAllPlayerStates() {
        return playerStates.values();
    }

    public void removePlayerState(String playerId) {
        playerStates.remove(playerId);
    }

    public boolean hasPlayerState(String playerId) {
        return playerStates.containsKey(playerId);
    }

    public List<Map<String, Object>> getFullPlayerStateMaps() {
        List<Map<String, Object>> maps = new ArrayList<>();
        for (PlayerState ps : playerStates.values()) {
            maps.add(ps.toFullMap());
        }
        return maps;
    }
}
