package MainServer.models;

import java.util.HashMap;
import java.util.Map;

public class PlayerState {
    private String playerId;
    private String username;
    private String characterId;
    private String currentAnimation;
    private String facingDirection;
    private double x;
    private double y;
    private int hp;
    private int maxHp;
    private String attackState;
    private boolean isMoving;
    private boolean isDead;
    private int attack;
    private int defense;
    private int level;

    public PlayerState() {}

    public PlayerState(String playerId, String username, String characterId,
                       String currentAnimation, String facingDirection,
                       double x, double y, int hp, int maxHp,
                       String attackState, boolean isMoving, boolean isDead,
                       int attack, int defense, int level) {
        this.playerId = playerId;
        this.username = username;
        this.characterId = characterId;
        this.currentAnimation = currentAnimation;
        this.facingDirection = facingDirection;
        this.x = x;
        this.y = y;
        this.hp = hp;
        this.maxHp = maxHp;
        this.attackState = attackState;
        this.isMoving = isMoving;
        this.isDead = isDead;
        this.attack = attack;
        this.defense = defense;
        this.level = level;
    }

    public Map<String, Object> toFullMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("playerId", playerId);
        map.put("username", username);
        map.put("characterId", characterId);
        map.put("characterName", username);
        map.put("currentAnimation", currentAnimation);
        map.put("direction", facingDirection);
        map.put("facingDirection", facingDirection);
        map.put("x", x);
        map.put("y", y);
        map.put("hp", hp);
        map.put("maxHp", maxHp);
        map.put("attackState", attackState);
        map.put("isMoving", isMoving);
        map.put("running", isMoving);
        map.put("isDead", isDead);
        map.put("alive", !isDead);
        return map;
    }

    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getCharacterId() { return characterId; }
    public void setCharacterId(String characterId) { this.characterId = characterId; }
    public String getCurrentAnimation() { return currentAnimation; }
    public void setCurrentAnimation(String currentAnimation) { this.currentAnimation = currentAnimation; }
    public String getFacingDirection() { return facingDirection; }
    public void setFacingDirection(String facingDirection) { this.facingDirection = facingDirection; }
    public double getX() { return x; }
    public void setX(double x) { this.x = x; }
    public double getY() { return y; }
    public void setY(double y) { this.y = y; }
    public int getHp() { return hp; }
    public void setHp(int hp) { this.hp = hp; }
    public int getMaxHp() { return maxHp; }
    public void setMaxHp(int maxHp) { this.maxHp = maxHp; }
    public String getAttackState() { return attackState; }
    public void setAttackState(String attackState) { this.attackState = attackState; }
    public boolean isMoving() { return isMoving; }
    public void setMoving(boolean moving) { isMoving = moving; }
    public boolean isDead() { return isDead; }
    public void setDead(boolean dead) { isDead = dead; }
    public int getAttack() { return attack; }
    public void setAttack(int attack) { this.attack = attack; }
    public int getDefense() { return defense; }
    public void setDefense(int defense) { this.defense = defense; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
}
