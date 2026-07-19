package MainServer.models;

import io.javalin.websocket.WsContext;
import java.util.Map;

public class PlayerSession {
    private String playerId;
    private WsContext context;
    private String characterId;
    private String characterName;
    private double x;
    private double y;
    private String direction;
    private boolean running;
    private long lastSeen;

    public PlayerSession() {}

    public PlayerSession(String playerId, WsContext context) {
        this.playerId = playerId;
        this.context = context;
        this.x = 464;
        this.y = 982;
        this.direction = "south";
        this.running = false;
        this.lastSeen = System.currentTimeMillis();
    }

    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public WsContext getContext() { return context; }
    public void setContext(WsContext context) { this.context = context; }
    public String getCharacterId() { return characterId; }
    public void setCharacterId(String characterId) { this.characterId = characterId; }
    public String getCharacterName() { return characterName; }
    public void setCharacterName(String characterName) { this.characterName = characterName; }
    public double getX() { return x; }
    public void setX(double x) { this.x = x; }
    public double getY() { return y; }
    public void setY(double y) { this.y = y; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public boolean isRunning() { return running; }
    public void setRunning(boolean running) { this.running = running; }
    public long getLastSeen() { return lastSeen; }
    public void setLastSeen(long lastSeen) { this.lastSeen = lastSeen; }

    public void updatePosition(double x, double y, String direction, boolean running) {
        this.x = x;
        this.y = y;
        this.direction = direction;
        this.running = running;
        this.lastSeen = System.currentTimeMillis();
    }

    public Map<String, Object> toStateMap() {
        var map = new java.util.HashMap<String, Object>();
        map.put("playerId", playerId);
        map.put("characterId", characterId);
        map.put("characterName", characterName);
        map.put("x", x);
        map.put("y", y);
        map.put("direction", direction);
        map.put("running", running);
        return map;
    }
}
