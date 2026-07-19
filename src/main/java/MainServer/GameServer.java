package MainServer;

import MainServer.controllers.CharacterController;
import MainServer.models.CharacterClass;
import MainServer.models.PlayerSession;
import MainServer.models.PlayerState;
import MainServer.services.BroadcastService;
import MainServer.services.CombatManager;
import MainServer.services.PlayerManager;
import MainServer.services.StateSynchronizer;
import MainServer.services.WorldState;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class GameServer {

    private static final WorldState worldState = new WorldState();
    private static final PlayerManager playerManager = new PlayerManager(worldState);
    private static final BroadcastService broadcast = new BroadcastService(worldState);
    private static final CombatManager combatManager = new CombatManager(worldState);
    private static final StateSynchronizer stateSync = new StateSynchronizer(broadcast, worldState);
    private static final ObjectMapper mapper = new ObjectMapper();

    public static void main(String[] args) {
        var app = Javalin.create(config -> {
            config.bundledPlugins.enableDevLogging();
            config.bundledPlugins.enableCors(cors -> cors.addRule(c -> c.anyHost()));
        }).start(7070);

        // ── REST Endpoints ──────────────────────────────────

        app.get("/ping", ctx -> ctx.result("Game server is online and running!"));

        app.post("/api/auth/register", ctx -> {
            var body = ctx.bodyAsClass(Map.class);
            ctx.status(201).json(Map.of(
                "token", "dev-token-" + System.currentTimeMillis(),
                "playerId", body.getOrDefault("username", "guest"),
                "expiresIn", 86400
            ));
        });

        app.post("/api/auth/login", ctx -> {
            var body = ctx.bodyAsClass(Map.class);
            String username = (String) body.getOrDefault("username", "guest");
            ctx.json(Map.of(
                "token", "dev-token-" + username,
                "playerId", username,
                "expiresIn", 86400
            ));
        });

        app.get("/api/auth/me", ctx -> {
            String auth = ctx.header("Authorization");
            if (auth == null || !auth.startsWith("Bearer ")) {
                ctx.status(401).json(Map.of("error", "UNAUTHORIZED", "message", "Missing or invalid token", "status", 401));
                return;
            }
            String playerId = auth.substring(7).replace("dev-token-", "");
            ctx.json(Map.of("id", playerId, "username", playerId));
        });

        app.get("/api/characters", CharacterController::getAllCharacters);
        app.get("/api/characters/{id}", CharacterController::getCharacterById);

        app.get("/api/players/{id}", ctx -> {
            String id = ctx.pathParam("id");
            var player = new HashMap<String, Object>();
            player.put("id", id);
            player.put("username", id);
            player.put("characterId", "fighter");
            player.put("level", 1);
            player.put("experience", 0);
            player.put("maxExperience", 100);
            player.put("hp", 120);
            player.put("maxHp", 120);
            player.put("attack", 15);
            player.put("defense", 8);
            player.put("kills", 0);
            player.put("position", Map.of("x", 464, "y", 982, "mapId", "village"));
            ctx.json(player);
        });

        app.put("/api/players/{id}/stats", ctx -> {
            String id = ctx.pathParam("id");
            var updatedStats = ctx.bodyAsClass(Map.class);
            System.out.println("[REST] Stats update for player " + id + ": " + updatedStats);
            ctx.json(Map.of("status", "ok", "message", "Stats updated"));
        });

        app.get("/api/maps", ctx -> {
            ctx.json(List.of(Map.of("id", "village", "name", "Village", "description", "The starting village")));
        });

        app.get("/api/maps/{id}", ctx -> {
            String mapId = ctx.pathParam("id");
            ctx.json(Map.of(
                "id", mapId,
                "name", mapId.substring(0, 1).toUpperCase() + mapId.substring(1),
                "spawnPoints", List.of(Map.of("x", 464, "y", 982, "type", "player1")),
                "enemySpawnPoints", List.of(
                    Map.of("x", 710, "y", 952, "type", "enemy_warrior"),
                    Map.of("x", 798, "y", 1028, "type", "enemy_mage"),
                    Map.of("x", 742, "y", 1120, "type", "enemy_ranger"),
                    Map.of("x", 816, "y", 1194, "type", "enemy_rogue"),
                    Map.of("x", 746, "y", 1266, "type", "enemy_healer")
                )
            ));
        });

        // ── WebSocket ───────────────────────────────────────

        app.ws("/game", ws -> {

            ws.onConnect(ctx -> {
                String playerId = UUID.randomUUID().toString();
                PlayerSession session = new PlayerSession(playerId, ctx);
                worldState.addPlayer(playerId, session);
                ctx.attribute("playerId", playerId);

                System.out.println("[CONNECT] " + playerId + " | Online: " + worldState.getOnlineCount());

                broadcast.send(ctx, Map.of(
                    "type", "CONNECTED",
                    "data", Map.of("playerId", playerId, "message", "Connected to server.")
                ));

                List<Map<String, Object>> playerMaps = worldState.getFullPlayerStateMaps();
                stateSync.sendServerState(ctx, playerMaps);
                System.out.println("[SERVER_STATE] Sent " + playerMaps.size() + " existing players to " + playerId);
            });

            ws.onMessage(ctx -> {
                try {
                    String raw = ctx.message();
                    System.out.println("[MSG] Raw: " + raw);

                    var root = mapper.readTree(raw);
                    String type = root.get("type").asText();
                    var data = root.get("data");

                    String playerId = ctx.attribute("playerId");
                    if (playerId == null) return;

                    String playerIdStr = playerId;
                    System.out.println("[MSG] " + type + " from " + playerIdStr);

                    switch (type) {
                        case "PLAYER_JOINED" -> {
                            System.out.println("[PLAYER_JOIN_RECEIVED] from " + playerIdStr);

                            String characterId;
                            String characterName;
                            double x = 464;
                            double y = 982;

                            if (data != null) {
                                characterId = data.has("characterId") ? data.get("characterId").asText() : "fighter";
                                characterName = data.has("characterName") ? data.get("characterName").asText() : characterId;
                                if (data.has("x")) x = data.get("x").asDouble();
                                if (data.has("y")) y = data.get("y").asDouble();
                            } else if (root.has("player")) {
                                var playerNode = root.get("player");
                                characterId = playerNode.has("characterId") ? playerNode.get("characterId").asText() : "fighter";
                                characterName = playerNode.has("characterName") ? playerNode.get("characterName").asText() : characterId;
                                if (playerNode.has("x")) x = playerNode.get("x").asDouble();
                                if (playerNode.has("y")) y = playerNode.get("y").asDouble();
                            } else {
                                System.err.println("[PLAYER_JOINED] No data or player field from " + playerIdStr);
                                return;
                            }

                            CharacterClass charClass = CharacterController.findById(characterId);
                            int maxHp = (charClass != null) ? charClass.getHp() : 100;
                            int baseAttack = (charClass != null) ? charClass.getAttack() : 10;
                            int baseDefense = (charClass != null) && charClass.getDefense() != null ? charClass.getDefense() : 5;

                            playerManager.joinPlayer(playerIdStr, characterId, characterName, x, y);
                            System.out.println("[JOIN] playerId=" + playerIdStr + " characterId=" + characterId);

                            PlayerState state = new PlayerState(
                                playerIdStr, characterName, characterId,
                                "idle", "south",
                                x, y, maxHp, maxHp,
                                "idle", false, false,
                                baseAttack, baseDefense, 1
                            );
                            worldState.addPlayerState(state);
                            System.out.println("[CURRENT_PLAYERS_COUNT] " + worldState.getOnlineCount());

                            List<Map<String, Object>> playerMaps = worldState.getFullPlayerStateMaps();
                            stateSync.sendServerState(ctx, playerMaps);
                            System.out.println("[BROADCASTING_STATE] SERVER_STATE to " + playerIdStr + " with " + playerMaps.size() + " players");

                            stateSync.broadcastPlayerJoined(state, playerIdStr);
                            System.out.println("[BROADCASTING_STATE] PLAYER_JOINED for " + playerIdStr);
                        }

                        case "PLAYER_MOVE" -> {
                            if (data == null) return;
                            double x = data.get("x").asDouble();
                            double y = data.get("y").asDouble();
                            String direction = data.get("direction").asText("south");
                            boolean running = data.get("running").asBoolean(false);

                            playerManager.updatePosition(playerIdStr, x, y, direction, running);

                            PlayerState state = worldState.getPlayerState(playerIdStr);
                            if (state != null) {
                                state.setX(x);
                                state.setY(y);
                                state.setFacingDirection(direction);
                                state.setMoving(running);
                                state.setCurrentAnimation(running ? "running" : "idle");
                            }

                            System.out.println("[MOVE] " + playerIdStr + " -> ("
                                + String.format("%.1f", x) + ", " + String.format("%.1f", y) + ") " + direction);

                            long now = System.currentTimeMillis();
                            stateSync.broadcastPlayerMoved(
                                state != null ? state : new PlayerState(playerIdStr, "", "", "", direction, x, y, 0, 0, "", running, false, 0, 0, 0),
                                now
                            );
                        }

                        case "PLAYER_ATTACK" -> {
                            if (data == null) return;

                            String targetId = data.has("targetId") ? data.get("targetId").asText() : null;
                            if (targetId == null) {
                                targetId = combatManager.findNearestTarget(playerIdStr);
                            }
                            String attackType = data.has("attackType") ? data.get("attackType").asText("melee") : "melee";

                            if (targetId != null && worldState.hasPlayerState(targetId)) {
                                CombatManager.AttackResult result = combatManager.processAttack(playerIdStr, targetId, attackType);
                                if (result != null) {
                                    long now = System.currentTimeMillis();
                                    stateSync.broadcastPlayerAttack(result, now);
                                    PlayerState target = worldState.getPlayerState(targetId);
                                    if (target != null) {
                                        stateSync.broadcastPlayerHpChanged(target);
                                        if (result.isTargetDied()) {
                                            stateSync.broadcastPlayerDied(targetId);
                                        }
                                    }
                                }
                            } else {
                                double x = data.has("x") ? data.get("x").asDouble() : 0;
                                double y = data.has("y") ? data.get("y").asDouble() : 0;
                                String direction = data.has("direction") ? data.get("direction").asText("south") : "south";
                                broadcast.broadcast(Map.of(
                                    "type", "PLAYER_ATTACK",
                                    "data", Map.of(
                                        "playerId", playerIdStr,
                                        "x", x,
                                        "y", y,
                                        "direction", direction,
                                        "timestamp", System.currentTimeMillis()
                                    )
                                ), playerIdStr);
                            }
                        }

                        case "ATTACK_REQUEST" -> {
                            if (data == null) return;
                            String targetId = data.get("targetId").asText();
                            String attackType = data.get("attackType").asText("melee");
                            System.out.println("[ATTACK_REQUEST] attacker=" + playerIdStr
                                + " target=" + targetId + " type=" + attackType);

                            CombatManager.AttackResult result = combatManager.processAttack(playerIdStr, targetId, attackType);
                            if (result != null) {
                                long now = System.currentTimeMillis();
                                stateSync.broadcastPlayerAttack(result, now);
                                PlayerState target = worldState.getPlayerState(targetId);
                                if (target != null) {
                                    stateSync.broadcastPlayerHpChanged(target);
                                    if (result.isTargetDied()) {
                                        stateSync.broadcastPlayerDied(targetId);
                                    }
                                }
                            }
                        }

                        case "RESPAWN_REQUEST" -> {
                            System.out.println("[RESPAWN_REQUEST] player=" + playerIdStr);
                            combatManager.respawnPlayer(playerIdStr);
                            PlayerState state = worldState.getPlayerState(playerIdStr);
                            if (state != null) {
                                stateSync.broadcastPlayerRespawn(state);
                                stateSync.broadcastPlayerHpChanged(state);
                            }
                        }

                        case "PLAYER_CHAT" -> {
                            if (data == null) return;
                            String message = data.get("message").asText();
                            PlayerSession session = worldState.getPlayer(playerIdStr);
                            String charName = (session != null) ? session.getCharacterName() : "Unknown";

                            System.out.println("[CHAT] " + playerIdStr + ": " + message);

                            broadcast.broadcastToAll(Map.of(
                                "type", "PLAYER_CHAT_BROADCAST",
                                "data", Map.of(
                                    "playerId", playerIdStr,
                                    "characterName", charName,
                                    "message", message,
                                    "timestamp", System.currentTimeMillis()
                                )
                            ));
                        }

                        default ->
                            System.out.println("[UNKNOWN] " + type + " from " + playerIdStr);
                    }
                } catch (Exception e) {
                    System.err.println("[ERROR] Processing message: " + e.getMessage());
                }
            });

            ws.onClose(ctx -> {
                String playerId = ctx.attribute("playerId");
                if (playerId != null) {
                    worldState.removePlayerState(playerId);
                    stateSync.broadcastPlayerLeft(playerId);
                }
                if (playerId != null) {
                    worldState.removePlayer(playerId);
                    System.out.println("[DISCONNECT] " + playerId + " | Online: " + worldState.getOnlineCount());
                }
            });
        });

        System.out.println("Server started on http://localhost:7070");
        System.out.println("WebSocket: ws://localhost:7070/game");
    }
}
