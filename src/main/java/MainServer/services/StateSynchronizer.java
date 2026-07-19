package MainServer.services;

import MainServer.models.PlayerState;
import io.javalin.websocket.WsContext;

import java.util.List;
import java.util.Map;

public class StateSynchronizer {

    private final BroadcastService broadcast;
    private final WorldState worldState;

    public StateSynchronizer(BroadcastService broadcast, WorldState worldState) {
        this.broadcast = broadcast;
        this.worldState = worldState;
    }

    public void sendServerState(WsContext ctx, List<Map<String, Object>> playerMaps) {
        broadcast.send(ctx, Map.of(
            "type", "SERVER_STATE",
            "data", Map.of("players", playerMaps)
        ));
    }

    public void broadcastPlayerJoined(PlayerState player, String excludePlayerId) {
        System.out.println("[BROADCAST] PLAYER_JOINED playerId=" + player.getPlayerId()
            + " characterId=" + player.getCharacterId());
        broadcast.broadcast(Map.of(
            "type", "PLAYER_JOINED",
            "data", player.toFullMap()
        ), excludePlayerId);
    }

    public void broadcastPlayerMoved(PlayerState player, long timestamp) {
        broadcast.broadcast(Map.of(
            "type", "PLAYER_MOVED",
            "data", Map.of(
                "playerId", player.getPlayerId(),
                "x", player.getX(),
                "y", player.getY(),
                "direction", player.getFacingDirection(),
                "running", player.isMoving(),
                "currentAnimation", player.getCurrentAnimation(),
                "timestamp", timestamp
            )
        ), player.getPlayerId());
    }

    public void broadcastPlayerAttack(CombatManager.AttackResult result, long timestamp) {
        PlayerState attacker = worldState.getPlayerState(result.getAttackerId());
        String direction = (attacker != null) ? attacker.getFacingDirection() : "south";
        double x = (attacker != null) ? attacker.getX() : 0;
        double y = (attacker != null) ? attacker.getY() : 0;

        broadcast.broadcastToAll(Map.of(
            "type", "PLAYER_ATTACK",
            "data", Map.of(
                "playerId", result.getAttackerId(),
                "targetId", result.getTargetId(),
                "attackType", result.getAttackType(),
                "damage", result.getDamage(),
                "direction", direction,
                "x", x,
                "y", y,
                "timestamp", timestamp
            )
        ));
    }

    public void broadcastPlayerHpChanged(PlayerState player) {
        System.out.println("[HP_UPDATE] player=" + player.getPlayerId()
            + " hp=" + player.getHp() + " maxHp=" + player.getMaxHp());
        broadcast.broadcastToAll(Map.of(
            "type", "PLAYER_HP_CHANGED",
            "data", Map.of(
                "playerId", player.getPlayerId(),
                "hp", player.getHp(),
                "maxHp", player.getMaxHp()
            )
        ));
    }

    public void broadcastPlayerAnimationChanged(PlayerState player) {
        broadcast.broadcast(Map.of(
            "type", "PLAYER_ANIMATION_CHANGED",
            "data", Map.of(
                "playerId", player.getPlayerId(),
                "currentAnimation", player.getCurrentAnimation(),
                "direction", player.getFacingDirection()
            )
        ), player.getPlayerId());
    }

    public void broadcastPlayerDied(String playerId) {
        System.out.println("[DEATH] player=" + playerId);
        broadcast.broadcastToAll(Map.of(
            "type", "PLAYER_DIED",
            "data", Map.of("playerId", playerId)
        ));
    }

    public void broadcastPlayerRespawn(PlayerState player) {
        broadcast.broadcastToAll(Map.of(
            "type", "PLAYER_RESPAWN",
            "data", player.toFullMap()
        ));
    }

    public void broadcastPlayerLeft(String playerId) {
        broadcast.broadcastToAll(Map.of(
            "type", "PLAYER_LEFT",
            "data", Map.of("playerId", playerId)
        ));
    }
}
