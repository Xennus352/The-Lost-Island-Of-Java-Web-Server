# Developer Guide — The Lost Island of Java (Backend Server)

A Java WebSocket + REST multiplayer server for a pirate-themed 2D top-down RPG. Built with **Javalin 6**, **Jackson**, and **Gradle**.

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Tech Stack](#2-tech-stack)
3. [Architecture](#3-architecture)
4. [Project Structure](#4-project-structure)
5. [Service Layer](#5-service-layer)
6. [WebSocket Protocol](#6-websocket-protocol)
7. [Message Flow](#7-message-flow)
8. [REST API](#8-rest-api)
9. [Client Reference](#9-client-reference)
10. [How to Extend](#10-how-to-extend)
11. [Build & Run](#11-build--run)

---

## 1. Project Overview

Java backend for **The Lost Island of Java** — an educational pirate RPG. Handles:

- **REST API** — authentication, player data, character classes, map data
- **WebSocket** — real-time multiplayer sync (positions, joins, leaves, chat)
- **Authoritative state** — server owns the `WorldState`; clients send inputs, server broadcasts results

The frontend is a **separate project** (React + Phaser 3 + TypeScript) that connects to this server.

---

## 2. Tech Stack

| Layer | Library | Purpose |
|-------|---------|---------|
| HTTP + WS | Javalin 6.7.0 | REST endpoints + WebSocket handler |
| JSON | Jackson 2.17.0 | Serialization (via `ObjectMapper`) |
| Build | Gradle (Kotlin DSL) | Compilation, dependency mgmt |
| Concurrency | `java.util.concurrent` | `ConcurrentHashMap` for thread-safe state |
| Java | JDK 17+ | Language runtime |

---

## 3. Architecture

```
                        ┌──────────────────────────────┐
                        │       GameServer.java         │
                        │  (entry point, REST, WS)      │
                        └──────┬────────────┬───────────┘
                               │            │
                    ┌──────────▼──┐   ┌─────▼──────────┐
                    │ WorldState  │   │ BroadcastService│
                    │ (data)      │   │ (messaging)     │
                    └──────┬──────┘   └────────────────┘
                           │
              ┌────────────┼────────────┐
              │            │            │
        ┌─────▼────┐ ┌────▼────┐ ┌─────▼─────┐
        │ Session  │ │  Player │ │  Player    │
        │ Manager  │ │ Manager │ │  Session   │
        │(lifecycle)│ │ (data)  │ │  (model)   │
        └──────────┘ └─────────┘ └────────────┘
```

**Design pattern:** Service layer with shared `WorldState`. Each service receives a `WorldState` reference and operates on it. `GameServer.java` orchestrates the WebSocket lifecycle by delegating to services.

---

## 4. Project Structure

```
src/main/java/MainServer/
├── GameServer.java                 Entry point, REST routes, WS handler wiring
├── controllers/
│   └── CharacterController.java    REST handlers for /api/characters
├── models/
│   ├── CharacterClass.java         Character class definition (id, name, stats)
│   ├── Player.java                 Player data model (id, stats, position)
│   ├── PlayerMoveData.java         Movement data POJO
│   ├── PlayerSession.java          WS session wrapper (playerId, context, position)
│   ├── Position.java               Coordinates (x, y, mapId)
│   └── WsMessage.java              Incoming WS message POJO
├── services/
│   ├── BroadcastService.java       Message sending/broadcasting
│   ├── PlayerManager.java          Player data validation and updates
│   ├── SessionManager.java         WS lifecycle (connect/disconnect)
│   └── WorldState.java             Authoritative state container
```

### Key Data Flows

| File | Lines | Responsibility |
|------|-------|---------------|
| `GameServer.java` | 297 | Entry point, REST routes, WS onConnect/onMessage/onClose |
| `BroadcastService.java` | 83 | Send to one client, broadcast with exclude, broadcast to all |
| `PlayerManager.java` | 49 | Validate player existence, update position/character data |
| `SessionManager.java` | 39 | Generate UUID, add/remove from WorldState |
| `WorldState.java` | 58 | `ConcurrentHashMap<String, PlayerSession>` accessors |
| `PlayerSession.java` | 67 | Per-connection model: context, position, character info |

---

## 5. Service Layer

### `WorldState.java`

The single authoritative state container. Holds a `ConcurrentHashMap<String, PlayerSession>`.

```java
worldState.addPlayer(id, session);         // on connect
worldState.removePlayer(id);               // on disconnect
worldState.getPlayer(id);                  // lookup
worldState.getJoinedPlayerStates(exclude); // snapshot for SERVER_STATE (filters characterId==null)
worldState.getAllJoinedPlayerStates();     // snapshot for broadcast (all joined)
```

Thread-safe read/write. No other class holds a reference to the raw map — all access goes through `WorldState` methods.

### `SessionManager.java`

Manages the WebSocket connection lifecycle:

- `onConnect(ctx)` — generates `UUID.randomUUID()`, creates `PlayerSession`, stores in `WorldState`, saves playerId as `ctx.attribute("playerId")`
- `onDisconnect(ctx)` — validates player exists, removes from `WorldState`, returns playerId or null
- `getContext(playerId)` — retrieves `WsContext` for direct messaging

### `PlayerManager.java`

Pure data validation layer:

- `joinPlayer(id, characterId, characterName, x, y)` — validates player exists before updating session data
- `updatePosition(id, x, y, direction, running)` — validates, delegates to `PlayerSession.updatePosition()`
- `hasJoined(id)` — checks if `characterId != null`
- `exists(id)` — checks if player is in world state

All operations log `[PLAYER] Missing player: <id>` if validation fails.

### `BroadcastService.java`

Message routing:

| Method | Scope | Exclusion |
|--------|-------|-----------|
| `send(ctx, msg)` | One client by `WsContext` | N/A |
| `sendTo(playerId, msg)` | One client by playerId | N/A |
| `broadcast(msg, excludePlayerId)` | All EXCEPT one | `session.getPlayerId().equals(excludePlayerId)` |
| `broadcastToAll(msg)` | All clients | None |

**Critical:** Exclusion is by **playerId string comparison**, not `WsContext` reference. Javalin creates a new `WsContext` per event, so reference comparison (`!=`) would never exclude the sender.

---

## 6. WebSocket Protocol

### Connection

```
ws://host:7070/game
```

No authentication token required in development. Server assigns a UUID on connect.

### Message Format

All messages are JSON. Incoming and outgoing use the same structure:

```json
// Outgoing (server → client)
{
  "type": "MESSAGE_TYPE",
  "data": { ... }
}

// Incoming (client → server)
{
  "type": "MESSAGE_TYPE",
  "data": { ... }
}
```

Exception: `PLAYER_JOINED` incoming from client uses a `"player"` field instead of `"data"`:

```json
{
  "type": "PLAYER_JOINED",
  "player": {
    "id": "uuid-from-CONNECTED",
    "x": 100,
    "y": 200
  }
}
```

### Server → Client Messages

| Type | When | Payload |
|------|------|---------|
| `CONNECTED` | WS handshake complete | `{ playerId: UUID, message: "Connected to server." }` |
| `SERVER_STATE` | On connect, after PLAYER_JOINED | `{ players: [{ id, x, y }] }` (flat, no `data` wrapper) |
| `PLAYER_JOINED` | New player joins | `{ player: { id, x, y } }` (flat, no `data` wrapper) |
| `PLAYER_MOVED` | Player moves | `{ data: { playerId, x, y, direction, running, timestamp } }` |
| `PLAYER_ATTACK` | Player attacks | `{ data: { playerId, x, y, direction, timestamp } }` |
| `PLAYER_CHAT_BROADCAST` | Player chats | `{ data: { playerId, characterName, message, timestamp } }` |
| `PLAYER_LEFT` | Player disconnects | `{ data: { playerId } }` |

### Client → Server Messages

| Type | Payload |
|------|---------|
| `PLAYER_JOINED` | `{ player: { id, x, y } }` |
| `PLAYER_MOVE` | `{ data: { x, y, direction, running } }` |
| `PLAYER_ATTACK` | `{ data: { x, y, direction } }` |
| `PLAYER_CHAT` | `{ data: { message } }` |

---

## 7. Message Flow

### Player Join (two clients)

```
C1 connects          →  Server: onConnect → generates UUID
                       Server → C1: CONNECTED { playerId }
                       Server → C1: SERVER_STATE { players: [] }
C1 sends JOIN        →  Server: stores in playerMap { id, x, y }
                       Server → C1: SERVER_STATE { players: [{ id, x, y }] }
                       Server broadcast PLAYER_JOINED → (no other clients)

C2 connects          →  Server → C2: CONNECTED { playerId }
                       Server → C2: SERVER_STATE { players: [C1's data] }
C2 sends JOIN        →  Server: stores C2 in playerMap
                       Server → C2: SERVER_STATE { players: [C1, C2] }
                       Server broadcast PLAYER_JOINED → C1 receives C2's data
```

### Player Movement

```
C1 sends PLAYER_MOVE → Server: updatePosition in PlayerSession
                       Server broadcast PLAYER_MOVED → C2 receives { playerId, x, y, direction, timestamp }
```

### Player Disconnect

```
C1 disconnects       →  Server: removePlayer from WorldState
                       Server broadcast PLAYER_LEFT → C2 receives { playerId }
```

---

## 8. REST API

| Method | Path | Description |
|--------|------|-------------|
| GET | `/ping` | Health check |
| POST | `/api/auth/register` | Dummy registration, returns token |
| POST | `/api/auth/login` | Dummy login, returns token |
| GET | `/api/auth/me` | Return user info from Bearer token |
| GET | `/api/characters` | List 5 character classes |
| GET | `/api/characters/{id}` | Single character class |
| GET | `/api/players/{id}` | Hardcoded player profile |
| PUT | `/api/players/{id}/stats` | Accept stats update (logged, not persisted) |
| GET | `/api/maps` | List maps |
| GET | `/api/maps/{id}` | Map data with spawn points |

---

## 9. Client Reference

The reference TypeScript client implementation lives in `client/` at the project root:

| File | Class | Responsibility |
|------|-------|---------------|
| `client/NetworkSystem.ts` | `NetworkSystem` | WebSocket transport, queuing, reconnection |
| `client/RemotePlayerManager.ts` | `RemotePlayerManager` | Remote player lifecycle, interpolation |
| `client/MultiplayerSystem.ts` | `MultiplayerSystem` | Coordinates Network + RemotePlayer, handles messages |

### NetworkSystem

```typescript
const net = new NetworkSystem("ws://localhost:7070/game");
const playerId = await net.connect();       // resolves after CONNECTED
net.send("PLAYER_MOVE", { x, y, direction, running });
net.on("PLAYER_MOVED", (data) => { ... });
net.close();
```

Features: pending message queue, exponential backoff reconnect (1s→2s→4s→8s→10s, max 5 attempts).

### RemotePlayerManager

- Stores `RemotePlayer` objects keyed by `playerId`
- Each has a `PositionSample[]` history buffer (max 10)
- `updateAll(delta)` interpolates render position 100ms behind real-time
- Linear interpolation between the two bracketing position samples
- Guards against: duplicate players (warns, rejects), missing players (warns on remove/move)

### MultiplayerSystem

Wires everything together:

```typescript
const mp = new MultiplayerSystem(serverUrl, scene, createSprite);
const playerId = await mp.connect();
mp.joinGame("fighter", "Hero", 464, 982);
// In update loop:
mp.update(delta);
```

Registers handlers for: `SERVER_STATE`, `PLAYER_JOINED`, `PLAYER_MOVED`, `PLAYER_ATTACK`, `PLAYER_LEFT`, `PLAYER_CHAT_BROADCAST`.

---

## 10. How to Extend

### Add a New Message Type

1. Add a `case` to the `switch (type)` block in `GameServer.java:152`
2. Call `broadcastService.broadcast(...)` or `broadcastService.sendTo(...)` as needed
3. Add client handler in `MultiplayerSystem.ts`

### Add a New Service

1. Create `services/NewService.java` with a `WorldState worldState` constructor parameter
2. Add static field in `GameServer.java`:
   ```java
   private static final NewService newService = new NewService(worldState);
   ```
3. Call `newService.method()` from onConnect/onMessage/onClose

### Add a New REST Endpoint

Add to `GameServer.java` before the WebSocket section:

```java
app.get("/api/example", ctx -> {
    ctx.json(Map.of("key", "value"));
});
```

### Add Player Data Fields

1. Add fields + getters/setters in `PlayerSession.java`
2. Update `toStateMap()` to include the new fields
3. Update `getJoinedPlayerStates()` format in `GameServer.java` if needed

### Change the Player Map Storage

The server maintains two player maps:
- `WorldState.players` — `ConcurrentHashMap<String, PlayerSession>` — internal session data
- `GameServer.playerMap` — `ConcurrentHashMap<String, Player>` — client-facing Player objects

If the client sends additional fields in `PLAYER_JOINED`, update the `Player` model and the SERVER_STATE/PLAYER_JOINED serialization in `GameServer.java`.

---

## 11. Build & Run

### Prerequisites

- JDK 17+
- Gradle (wrapper included)

### Commands

```bash
./gradlew compileJava     # Compile only
./gradlew run             # Start server on port 7070
```

### Testing

```bash
curl http://localhost:7070/ping
# → Game server is online and running!
```

### Connect via Python (quick test)

```python
import asyncio, json, websockets

async def test():
    async with websockets.connect('ws://localhost:7070/game') as ws:
        msg = json.loads(await ws.recv())
        pid = msg['data']['playerId']
        print(f'CONNECTED: {pid}')

        msg = json.loads(await ws.recv())
        print(f'SERVER_STATE: {msg}')

        await ws.send(json.dumps({
            "type": "PLAYER_JOINED",
            "player": {"id": pid, "x": 100, "y": 200}
        }))
        msg = json.loads(await ws.recv())
        print(f'After join: {msg}')

asyncio.run(test())
```

### Server Log Tags

| Tag | Event |
|-----|-------|
| `[CONNECT]` | New WebSocket connection |
| `[DISCONNECT]` | WebSocket closed |
| `[MSG] Raw:` | Raw incoming JSON |
| `[MSG]` | Parsed message type |
| `[PLAYER_JOIN_RECEIVED]` | PLAYER_JOINED message received |
| `[PLAYER_ADDED]` | Player stored in map |
| `[CURRENT_PLAYERS_COUNT]` | Current player count |
| `[BROADCASTING_STATE]` | SERVER_STATE or PLAYER_JOINED sent |
| `[PLAYER_REMOVED]` | Player removed on disconnect |
| `[BROADCAST]` | Broadcast to N clients |
| `[SEND]` | Direct send failure |
| `[ERROR]` | Message processing error |
| `[UNKNOWN]` | Unhandled message type |

### Common Issues

**Players not appearing:** Verify the client sends `PLAYER_JOINED` with `"player"` field (not `"data"`). Check server logs for `[PLAYER_JOIN_RECEIVED]` — if missing, the message format is wrong.

**Duplicate players:** The `playerMap` uses the UUID from `CONNECTED` as key. The client must send the same UUID back in `PLAYER_JOINED.player.id`. Each connection gets a unique UUID.

**Broadcasts not reaching clients:** The exclude mechanism compares by playerId string (`session.getPlayerId().equals(excludePlayerId)`). If the broadcast uses `null` for `excludePlayerId`, it sends to all (including sender). Check `BroadcastService.java:42`.
