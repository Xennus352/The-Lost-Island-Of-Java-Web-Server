import { NetworkSystem } from './NetworkSystem';
import { RemotePlayerManager, RemotePlayerData } from './RemotePlayerManager';

export class MultiplayerSystem {
    private network: NetworkSystem;
    private remotePlayers: RemotePlayerManager;
    private playerId: string | null = null;
    private joined = false;

    constructor(
        serverUrl: string,
        scene: any,
        createSprite: (data: RemotePlayerData) => any
    ) {
        this.network = new NetworkSystem(serverUrl);
        this.remotePlayers = new RemotePlayerManager(scene, createSprite);
        this.registerHandlers();
    }

    async connect(): Promise<string> {
        this.playerId = await this.network.connect();
        return this.playerId;
    }

    joinGame(characterId: string, characterName: string, x: number, y: number): void {
        if (this.joined) {
            console.warn('[Multiplayer] Already joined, ignoring duplicate');
            return;
        }
        this.joined = true;
        this.network.send('PLAYER_JOINED', { characterId, characterName, x, y });
    }

    sendMove(x: number, y: number, direction: string, running: boolean): void {
        this.network.send('PLAYER_MOVE', {
            x, y, direction, running,
            timestamp: Date.now()
        });
    }

    sendAttack(x: number, y: number, direction: string): void {
        this.network.send('PLAYER_ATTACK', {
            x, y, direction,
            timestamp: Date.now()
        });
    }

    sendChat(message: string): void {
        this.network.send('PLAYER_CHAT', { message });
    }

    update(delta: number): void {
        this.remotePlayers.updateAll(delta);
    }

    getNetwork(): NetworkSystem {
        return this.network;
    }

    getRemotePlayers(): RemotePlayerManager {
        return this.remotePlayers;
    }

    getPlayerId(): string | null {
        return this.playerId;
    }

    hasJoined(): boolean {
        return this.joined;
    }

    disconnect(): void {
        this.remotePlayers.clear();
        this.joined = false;
        this.network.close();
    }

    private registerHandlers(): void {
        this.network.on('SERVER_STATE', (data: { players: RemotePlayerData[] }) => {
            for (const playerData of data.players) {
                this.remotePlayers.addPlayer(playerData);
            }
            console.log(`[Multiplayer] SERVER_STATE: ${data.players.length} existing players`);
        });

        this.network.on('PLAYER_STATE', (data: { players: RemotePlayerData[] }) => {
            for (const playerData of data.players) {
                this.remotePlayers.addPlayer(playerData);
            }
            console.log(`[Multiplayer] PLAYER_STATE: ${data.players.length} existing players`);
        });

        this.network.on('PLAYER_JOINED', (data: RemotePlayerData) => {
            this.remotePlayers.addPlayer(data);
            console.log(`[Multiplayer] ${data.characterName} joined`);
        });

        this.network.on('PLAYER_MOVED', (data: any) => {
            this.remotePlayers.updatePosition(data);
        });

        this.network.on('PLAYER_ATTACK', (data: any) => {
            const player = this.remotePlayers.getPlayer(data.playerId);
            if (player) {
                player.renderState.direction = data.direction;
                if (player.sprite && typeof player.sprite.play === 'function') {
                    player.sprite.play(`${data.direction}_attack`);
                }
            }
        });

        this.network.on('PLAYER_LEFT', (data: { playerId: string }) => {
            this.remotePlayers.removePlayer(data.playerId);
            console.log(`[Multiplayer] Player left: ${data.playerId.slice(0, 8)}...`);
        });

        this.network.on('PLAYER_CHAT_BROADCAST', (data: any) => {
            console.log(`[Chat] ${data.characterName}: ${data.message}`);
        });
    }
}
