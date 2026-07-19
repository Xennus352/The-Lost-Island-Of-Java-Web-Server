# Javalin Backend — Integration Guide

## Overview

The frontend is a browser-based game (React + Phaser 3). The Java backend will handle:
- **Game state persistence** (player data, inventory, progression)
- **Multiplayer sync** (player positions, NPC states, combat events)
- **Authentication** (login/session management)
- **RMI** for Java-to-Java communication (internal services, not browser-facing)

---

## Communication Architecture

```
Browser (TypeScript)                      Java Server
┌────────────────────┐                   ┌───────────────────────┐
│  React + Phaser    │                   │  Javalin (HTTP/WS)    │
│                    │   REST (axios)    │                       │
│  axios ────────────┼──────────────────►│  Javalin API          │
│                    │                   │  └─ Auth/Player/Data  │
│                    │   WebSocket       │                       │
│  WebSocket ────────┼──────────────────►│  WSHandler            │
│                    │                   │  └─ Game state sync   │
│                    │                   │                       │
│                    │                   │  Java RMI Registry    │
│                    │                   │  └─ Internal services │
└────────────────────┘                   └───────────────────────┘
```

### Key Points

| Protocol | Purpose | Library (Frontend) | Library (Backend) |
|---|---|---|---|
| **REST** | Auth, character CRUD, inventory, static data | axios | Javalin HTTP routes |
| **WebSocket** | Real-time game state (movement, combat, NPCs) | Native `WebSocket` or `socket.io-client` | Javalin WS handlers |
| **RMI** | Java-internal: server↔server, admin tools, microservices | N/A (not browser-accessible) | `java.rmi.*` |

---

## 1. REST API Endpoints

### Authentication

| Method | Path | Description |
|---|---|---|
| POST | `/api/auth/register` | Create account |
| POST | `/api/auth/login` | Login, returns JWT/session token |
| POST | `/api/auth/logout` | Invalidate session |
| GET | `/api/auth/me` | Get current user info |

### Player Data

| Method | Path | Description |
|---|---|---|
| GET | `/api/players/{id}` | Get player profile & stats |
| PUT | `/api/players/{id}/stats` | Update HP, XP, level, kills |
| GET | `/api/players/{id}/inventory` | Get inventory items |
| POST | `/api/players/{id}/inventory` | Add item to inventory |

### Game Data

| Method | Path | Description |
|---|---|---|
| GET | `/api/characters` | List available character classes |
| GET | `/api/maps` | List available maps |
| GET | `/api/maps/{id}` | Get map data (spawn points, enemies) |

### Request/Response Format

```jsonc
// POST /api/auth/login
// Request:
{ "username": "player1", "password": "secret" }
// Response:
{ "token": "jwt...", "playerId": "123", "expiresIn": 86400 }

// GET /api/players/{id}
// Response:
{
  "id": "123",
  "username": "player1",
  "characterId": "fighter",
  "level": 5,
  "experience": 450,
  "maxExperience": 600,
  "hp": 120,
  "maxHp": 160,
  "attack": 23,
  "defense": 13,
  "kills": 42,
  "position": { "x": 464, "y": 982, "mapId": "village" }
}
```

### Exception Handling

```jsonc
// Error response format:
{
  "error": "PLAYER_NOT_FOUND",
  "message": "Player with id 123 not found",
  "status": 404
}
```

---

## 2. WebSocket — Real-Time Game Sync

WebSocket is needed for smooth gameplay because REST polling would be too slow for:
- Player position updates (every frame / 50ms)
- Combat events (hit registration, damage)
- NPC state changes (aggro, health, death/respawn)
- Chat messages between players

### Connection

```
ws://host:port/ws/game?token={jwt}
```

### Message Format

All messages are JSON with a `type` field for routing:

```jsonc
// Client → Server
{
  "type": "PLAYER_MOVE",
  "data": {
    "x": 520.5,
    "y": 1003.2,
    "direction": "south",
    "running": false,
    "timestamp": 1720000000000
  }
}

// Server → Client
{
  "type": "PLAYER_MOVED",
  "data": {
    "playerId": "123",
    "x": 520.5,
    "y": 1003.2,
    "direction": "south",
    "running": false,
    "timestamp": 1720000000000
  }
}
```

### Message Types

| Type | Direction | Description |
|---|---|---|
| `PLAYER_MOVE` | C→S | Player movement input |
| `PLAYER_MOVED` | S→C | Broadcast player position to nearby players |
| `PLAYER_ATTACK` | C→S | Player initiated attack |
| `PLAYER_ATTACKED` | S→C | Broadcast attack + damage result |
| `ENEMY_STATE` | S→C | NPC state change (aggro, hp, death, respawn) |
| `NPC_DIALOGUE` | C→S | Player interacting with NPC |
| `NPC_DIALOGUE_RESPONSE` | S→C | NPC dialogue lines from server |
| `PLAYER_CHAT` | C→S | Chat message |
| `PLAYER_CHAT_BROADCAST` | S→C | Chat message broadcast |
| `PLAYER_JOINED` | S→C | Player entered area |
| `PLAYER_LEFT` | S→C | Player left area |

### Javalin WebSocket Handler

```java
// Server-side handler
app.ws("/ws/game", ws -> {
    ws.onConnect(ctx -> {
        String token = ctx.queryParam("token");
        // Validate JWT, associate session with player
        sessions.put(playerId, ctx);
        broadcast(new Message("PLAYER_JOINED", playerData));
    });

    ws.onMessage(ctx -> {
        Message msg = Json.parse(ctx.message());
        switch (msg.type) {
            case "PLAYER_MOVE" -> handlePlayerMove(ctx, msg);
            case "PLAYER_ATTACK" -> handlePlayerAttack(ctx, msg);
            case "NPC_DIALOGUE" -> handleNpcDialogue(ctx, msg);
            case "PLAYER_CHAT" -> handleChat(ctx, msg);
        }
    });

    ws.onClose(ctx -> {
        sessions.remove(playerId);
        broadcast(new Message("PLAYER_LEFT", playerId));
    });
});
```

### Frontend WebSocket Integration

> Place in `src/network/GameSocket.ts`

```typescript
export class GameSocket {
    private ws: WebSocket;
    private listeners = new Map<string, Set<(data: any) => void>>();

    constructor(token: string) {
        this.ws = new WebSocket(`ws://${host}/ws/game?token=${token}`);
        this.ws.onmessage = (event) => {
            const msg = JSON.parse(event.data);
            const handlers = this.listeners.get(msg.type);
            handlers?.forEach(fn => fn(msg.data));
        };
    }

    send(type: string, data: object): void {
        this.ws.send(JSON.stringify({ type, data }));
    }

    on(type: string, fn: (data: any) => void): void {
        if (!this.listeners.has(type)) this.listeners.set(type, new Set());
        this.listeners.get(type)!.add(fn);
    }

    close(): void { this.ws.close(); }
}
```

### Integration Points in Phaser

In `WorldScene.update()`, instead of local state updates, send to server and apply authoritative state:

```typescript
// WorldScene.ts — partial example
private gameSocket!: GameSocket;

create(): void {
    this.gameSocket = new GameSocket(authToken);
    this.gameSocket.on('PLAYER_MOVED', (data) => {
        // Update other players' positions from server
    });
    this.gameSocket.on('PLAYER_ATTACKED', (data) => {
        // Apply damage from server-authoritative combat
    });
}

updatePlayer(time: number, delta: number): void {
    const movement = this.keyboard.getMovement();
    if (movement.x !== 0 || movement.y !== 0) {
        this.gameSocket.send('PLAYER_MOVE', {
            x: this.player.x,
            y: this.player.y,
            direction: this.player.currentDirection,
            running: movement.running,
            timestamp: Date.now()
        });
    }
}
```

---

## 3. RMI — Java Internal Communication

**RMI cannot be used directly between the browser (JS/TS) and the Java server.** It only works Java-to-Java.

### When to Use RMI

- **Microservice architecture:** Separate Java services (game logic, auth, messaging) communicate via RMI
- **Admin tools:** Java desktop admin panel connects to server via RMI
- **Java game clients:** If you also have a Java-based game client (desktop/Android), it can use RMI instead of WebSockets
- **Server clustering:** Multiple game server instances sync state via RMI

### RMI Setup (Javalin + RMI)

```java
// Remote interface
public interface GameServerRemote extends Remote {
    PlayerData getPlayer(String playerId) throws RemoteException;
    void updatePlayerStats(String playerId, PlayerStats stats) throws RemoteException;
    List<PlayerData> getPlayersInArea(String mapId, int x, int y, int radius) throws RemoteException;
}

// Implementation
public class GameServerImpl extends UnicastRemoteObject implements GameServerRemote {
    // ... implementation

    public static void main(String[] args) {
        // Start Javalin HTTP/WS server
        Javalin app = Javalin.create().start(7000);

        // Start RMI registry
        LocateRegistry.createRegistry(1099);
        Naming.rebind("rmi://localhost/GameServer", new GameServerImpl());
    }
}
```

### RMI Architecture

```
┌──────────────┐   RMI    ┌───────────────────┐
│ Admin Tool   │◄────────►│  RMI Registry     │
│ (Java Swing) │          │  (port 1099)       │
└──────────────┘          └────────┬──────────┘
                                   │ binds
┌──────────────┐   RMI    ┌────────▼──────────┐
│ Auth Service │◄────────►│  Game Server      │
│ (Java)       │          │  (Javalin + RMI)  │
└──────────────┘          └────────┬──────────┘
                                   │
┌──────────────┐   WS      ┌───────▼────────┐
│ Browser FE   │◄─────────►│  WS Handler    │
│ (JS/TS)      │           │  (Javalin WS)  │
└──────────────┘           └────────────────┘
```

---

## 4. Data Mapping — TypeScript ↔ Java

### Java Entity Classes (Server)

```java
// Player.java
public class Player {
    private String id;
    private String username;
    private String characterId;       // matches Characters.ts id field
    private int level;
    private int experience;
    private int maxExperience;
    private int hp;
    private int maxHp;
    private int attack;
    private int defense;
    private int kills;
    private Position position;
    // getters/setters
}

// Position.java
public class Position {
    private double x;
    private double y;
    private String mapId;             // "village", "beach", "jungle"
}

// CharacterClass.java — mirror of src/data/Characters.ts
public class CharacterClass {
    private String id;                // "fighter", "mage", etc.
    private String name;
    private int hp;
    private int attack;
    private int speed;
    private int defense;
    private String assetFolder;
    private int attackRange;
    private int attackCooldown;
    private String description;
}
```

### JSON Serialization

Use **Jackson** (Javalin's default) or **Gson** for JSON. Ensure field naming matches the TypeScript interfaces.

**Critical naming alignment:**

| TypeScript (Characters.ts) | Java (CharacterClass.java) |
|---|---|
| `id: string` | `String id` |
| `name: string` | `String name` |
| `hp: number` | `int hp` |
| `attack: number` | `int attack` |
| `speed: number` | `int speed` |
| `defense?: number` | `Integer defense` (nullable) |
| `assetFolder: string` | `String assetFolder` |
| `attackRange?: number` | `Integer attackRange` |
| `attackCooldown?: number` | `Integer attackCooldown` |

---

## 5. Authentication Flow

```
Browser                              Javalin Server
  │                                       │
  │  POST /api/auth/login                 │
  │  { username, password }               │
  │──────────────────────────────────────►│
  │                                       │── Verify credentials
  │  { token: "jwt...", player }          │── Generate JWT
  │◄──────────────────────────────────────│
  │                                       │
  │  ws://host/ws/game?token=jwt...       │
  │──────────────────────────────────────►│── Validate JWT
  │                                       │── Register WS session
  │                                       │
  │  PLAYER_MOVE { x, y, ... }           │
  │──────────────────────────────────────►│── Authoritative update
```

### JWT Payload

```json
{
  "sub": "playerId",
  "username": "player1",
  "iat": 1720000000,
  "exp": 1720086400
}
```

### Javalin JWT Middleware

```java
app.before("/api/*", ctx -> {
    String auth = ctx.header("Authorization");
    if (auth == null || !auth.startsWith("Bearer ")) {
        throw new UnauthorizedResponse();
    }
    String token = auth.substring(7);
    Claims claims = JwtValidator.validate(token);
    ctx.attribute("playerId", claims.getSubject());
});
```

---

## 6. State Synchronization Strategy

### Authoritative Server

The server is the source of truth for all game state. The client sends inputs, the server validates and broadcasts results.

```
Client Action           Server Response
─────────────           ───────────────
Move input ───────────► Validate position
                        Check collision
                        Update server state
                    ◄── Broadcast PLAYER_MOVED
                    
Attack input ─────────► Validate range/cooldown
                        Calculate damage
                        Update enemy HP
                    ◄── Broadcast PLAYER_ATTACKED
                    ◄── Broadcast ENEMY_STATE (if killed/aggro)
```

### Area of Interest (AOI)

For multiplayer, divide the map into chunks or use distance-based broadcasting so players only receive updates from nearby players:

```java
void broadcastInRange(Message msg, Position center, int radius) {
    for (var session : sessions.values()) {
        if (distance(session.position, center) <= radius) {
            session.send(msg);
        }
    }
}
```

### Lag Compensation

- Client predicts movement immediately (local interpolation)
- Server corrects position if it differs from authoritative state
- Send timestamps with each update for latency calculation

---

## 7. Project Setup (Maven)

### pom.xml Dependencies

```xml
<dependencies>
    <!-- Javalin Web + WS -->
    <dependency>
        <groupId>io.javalin</groupId>
        <artifactId>javalin</artifactId>
        <version>6.5.0</version>
    </dependency>

    <!-- JSON -->
    <dependency>
        <groupId>com.fasterxml.jackson.core</groupId>
        <artifactId>jackson-databind</artifactId>
        <version>2.18.0</version>
    </dependency>

    <!-- JWT -->
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-api</artifactId>
        <version>0.12.6</version>
    </dependency>
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-impl</artifactId>
        <version>0.12.6</version>
        <scope>runtime</scope>
    </dependency>
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-jackson</artifactId>
        <version>0.12.6</version>
        <scope>runtime</scope>
    </dependency>

    <!-- Database (choose one) -->
    <dependency>
        <groupId>org.postgresql</groupId>
        <artifactId>postgresql</artifactId>
        <version>42.7.4</version>
    </dependency>
    <!-- or: H2 for dev -->
    <dependency>
        <groupId>com.h2database</groupId>
        <artifactId>h2</artifactId>
        <version>2.3.232</version>
        <scope>runtime</scope>
    </dependency>

    <!-- RMI (built into JDK, no extra dep) -->

    <!-- Logging -->
    <dependency>
        <groupId>ch.qos.logback</groupId>
        <artifactId>logback-classic</artifactId>
        <version>1.5.12</version>
    </dependency>
</dependencies>
```

### Server Entry Point

```java
public class GameServer {
    public static void main(String[] args) throws Exception {
        // Start RMI registry
        LocateRegistry.createRegistry(1099);
        GameServerImpl gameService = new GameServerImpl();
        Naming.rebind("rmi://localhost/GameServer", gameService);

        // Start Javalin
        Javalin app = Javalin.create(config -> {
            config.plugins.enableCors(cors -> cors.add(c -> c.anyHost()));
        }).start(7000);

        // REST routes
        app.post("/api/auth/login", AuthController::login);
        app.get("/api/players/{id}", PlayerController::getPlayer);
        app.put("/api/players/{id}/stats", PlayerController::updateStats);

        // WebSocket
        app.ws("/ws/game", new GameWebSocketHandler(gameService));
    }
}
```

---

## 8. Recommended Frontend Files to Create

| File | Purpose |
|---|---|
| `src/network/GameSocket.ts` | WebSocket client wrapper |
| `src/network/api.ts` | Axios instance + interceptors (auth headers) |
| `src/network/endpoints.ts` | API endpoint constants + types |
| `src/network/types.ts` | Shared message types for WS communication |

---

## 9. Key Considerations

- **RMI is Java-only.** For browser clients, use WebSocket. RMI is only useful if you have Java services talking to each other.
- **Javalin runs on its own port** (e.g. 7000). Configure CORS in Javalin to allow requests from the Vite dev server (usually localhost:5173).
- **WebSocket reconnection.** The browser client must handle disconnects and reconnect with exponential backoff.
- **State authority.** Never trust client data. Validate all positions, stats, and actions on the server.
- **Database.** Use PostgreSQL for production, H2 for local development. Javalin + JDBC/jOOQ/Hibernate for persistence.
- **Asset serving.** Consider whether assets (sprites, maps) should be served by Javalin or remain static in Vite's `public/` folder. For development, Vite's dev server is fine. For production, you might want Javalin to serve them or use a CDN.
