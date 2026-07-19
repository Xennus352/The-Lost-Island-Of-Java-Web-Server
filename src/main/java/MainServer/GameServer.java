package MainServer;

import MainServer.controllers.CharacterController;
import MainServer.models.Player;
import MainServer.models.PlayerSession;
import MainServer.models.Position;
import MainServer.services.BroadcastService;
import MainServer.services.PlayerManager;
import MainServer.services.WorldState;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class GameServer {

    private static final WorldState worldState = new WorldState();
    private static final PlayerManager playerManager = new PlayerManager(worldState);
    private static final BroadcastService broadcast = new BroadcastService(worldState);
    private static final ObjectMapper mapper = new ObjectMapper();

    private static final ConcurrentHashMap<String, Player> playerMap = new ConcurrentHashMap<>();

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

                // Send CONNECTED with assigned playerId
                broadcast.send(ctx, Map.of(
                    "type", "CONNECTED",
                    "data", Map.of("playerId", playerId, "message", "Connected to server.")
                ));

                // Send SERVER_STATE with existing players
                List<Map<String, Object>> playerList = new java.util.ArrayList<>();
                for (Player p : playerMap.values()) {
                    Map<String, Object> entry = new HashMap<>();
                    entry.put("id", p.getId());
                    entry.put("x", p.getPosition() != null ? p.getPosition().getX() : 0);
                    entry.put("y", p.getPosition() != null ? p.getPosition().getY() : 0);
                    playerList.add(entry);
                }
                broadcast.send(ctx, Map.of(
                    "type", "SERVER_STATE",
                    "players", playerList
                ));
                System.out.println("[SERVER_STATE] Sent " + playerList.size() + " existing players to " + playerId);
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

                            var playerNode = root.get("player");
                            String clientId = playerNode.get("id").asText();
                            double x = playerNode.get("x").asDouble();
                            double y = playerNode.get("y").asDouble();

                            Player player = new Player();
                            player.setId(clientId);
                            player.setPosition(new Position(x, y, "village"));

                            playerMap.put(clientId, player);
                            System.out.println("[PLAYER_ADDED] " + clientId + " at (" + x + ", " + y + ")");
                            System.out.println("[CURRENT_PLAYERS_COUNT] " + playerMap.size());

                            // Send SERVER_STATE to the joiner with all connected players
                            List<Map<String, Object>> playerList = new java.util.ArrayList<>();
                            for (Player p : playerMap.values()) {
                                Map<String, Object> entry = new HashMap<>();
                                entry.put("id", p.getId());
                                entry.put("x", p.getPosition() != null ? p.getPosition().getX() : 0);
                                entry.put("y", p.getPosition() != null ? p.getPosition().getY() : 0);
                                playerList.add(entry);
                            }
                            broadcast.send(ctx, Map.of(
                                "type", "SERVER_STATE",
                                "players", playerList
                            ));
                            System.out.println("[BROADCASTING_STATE] SERVER_STATE to " + playerIdStr + " with " + playerList.size() + " players");

                            // Broadcast PLAYER_JOINED to every other connected player
                            broadcast.broadcast(Map.of(
                                "type", "PLAYER_JOINED",
                                "player", Map.of(
                                    "id", clientId,
                                    "x", x,
                                    "y", y
                                )
                            ), playerIdStr);
                            System.out.println("[BROADCASTING_STATE] PLAYER_JOINED for " + clientId);
                        }

                        case "PLAYER_MOVE" -> {
                            double x = data.get("x").asDouble();
                            double y = data.get("y").asDouble();
                            String direction = data.get("direction").asText("south");
                            boolean running = data.get("running").asBoolean(false);

                            playerManager.updatePosition(playerIdStr, x, y, direction, running);

                            System.out.println("[MOVE] " + playerIdStr + " -> ("
                                + String.format("%.1f", x) + ", " + String.format("%.1f", y) + ") " + direction);

                            broadcast.broadcast(Map.of(
                                "type", "PLAYER_MOVED",
                                "data", Map.of(
                                    "playerId", playerIdStr,
                                    "x", x,
                                    "y", y,
                                    "direction", direction,
                                    "running", running,
                                    "timestamp", System.currentTimeMillis()
                                )
                            ), playerIdStr);
                        }

                        case "PLAYER_ATTACK" -> {
                            double x = data.get("x").asDouble();
                            double y = data.get("y").asDouble();
                            String direction = data.get("direction").asText("south");

                            System.out.println("[ATTACK] " + playerIdStr);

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

                        case "PLAYER_CHAT" -> {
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
                    worldState.removePlayer(playerId);
                    System.out.println("[DISCONNECT] " + playerId + " | Online: " + worldState.getOnlineCount());
                    broadcast.broadcastToAll(Map.of(
                        "type", "PLAYER_LEFT",
                        "data", Map.of("playerId", playerId)
                    ));
                }
                if (playerId != null && playerMap.containsKey(playerId)) {
                    playerMap.remove(playerId);
                    System.out.println("[PLAYER_REMOVED] " + playerId);
                }
            });
        });

        System.out.println("Server started on http://localhost:7070");
        System.out.println("WebSocket: ws://localhost:7070/game");
    }
}
