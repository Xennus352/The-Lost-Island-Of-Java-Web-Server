interface PositionSample {
    x: number;
    y: number;
    timestamp: number;
}

interface RenderState {
    x: number;
    y: number;
    direction: string;
    running: boolean;
}

interface RemotePlayerData {
    playerId: string;
    characterId: string;
    characterName: string;
    x: number;
    y: number;
    direction: string;
    running: boolean;
}

interface MoveData {
    playerId: string;
    x: number;
    y: number;
    direction: string;
    running: boolean;
    timestamp: number;
}

const INTERPOLATION_DELAY_MS = 100;
const MAX_HISTORY = 10;

export class RemotePlayerManager {
    private players = new Map<string, RemotePlayer>();

    constructor(
        private scene: any,
        private createSprite: (data: RemotePlayerData) => any
    ) {}

    addPlayer(data: RemotePlayerData): void {
        if (this.players.has(data.playerId)) {
            console.warn(`[RemotePlayer] Duplicate player rejected: ${data.playerId}`);
            return;
        }
        const sprite = this.createSprite(data);
        const player: RemotePlayer = {
            data,
            sprite,
            renderState: { x: data.x, y: data.y, direction: data.direction, running: data.running },
            history: [{
                x: data.x,
                y: data.y,
                timestamp: performance.now()
            }]
        };
        this.players.set(data.playerId, player);
    }

    removePlayer(playerId: string): void {
        const player = this.players.get(playerId);
        if (!player) {
            console.warn(`[RemotePlayer] Missing player (cannot remove): ${playerId}`);
            return;
        }
        if (player.sprite && typeof player.sprite.destroy === 'function') {
            player.sprite.destroy();
        }
        this.players.delete(playerId);
    }

    updatePosition(data: MoveData): void {
        const player = this.players.get(data.playerId);
        if (!player) {
            console.warn(`[RemotePlayer] Missing player (cannot move): ${data.playerId}`);
            return;
        }
        const now = performance.now();
        const sample: PositionSample = {
            x: data.x,
            y: data.y,
            timestamp: data.timestamp || now
        };
        player.history.push(sample);
        if (player.history.length > MAX_HISTORY) {
            player.history.shift();
        }
        player.data.direction = data.direction;
        player.data.running = data.running;
    }

    updateAll(_delta: number): void {
        const now = performance.now();
        const targetTime = now - INTERPOLATION_DELAY_MS;

        for (const player of this.players.values()) {
            const renderPos = this.interpolate(player.history, targetTime);
            if (renderPos) {
                player.renderState.x = renderPos.x;
                player.renderState.y = renderPos.y;
            }
            if (player.sprite) {
                player.sprite.x = player.renderState.x;
                player.sprite.y = player.renderState.y;
                this.updateSpriteAppearance(player);
            }
        }
    }

    private interpolate(history: PositionSample[], targetTime: number): { x: number; y: number } | null {
        if (history.length === 0) return null;
        if (history.length === 1) return { x: history[0].x, y: history[0].y };

        for (let i = 0; i < history.length - 1; i++) {
            const a = history[i];
            const b = history[i + 1];
            if (targetTime >= a.timestamp && targetTime <= b.timestamp) {
                const t = (targetTime - a.timestamp) / (b.timestamp - a.timestamp);
                return {
                    x: a.x + (b.x - a.x) * t,
                    y: a.y + (b.y - a.y) * t
                };
            }
        }
        const last = history[history.length - 1];
        return { x: last.x, y: last.y };
    }

    private updateSpriteAppearance(player: RemotePlayer): void {
        const sprite = player.sprite;
        if (sprite.setFlipX) {
            sprite.setFlipX(player.data.direction === 'west');
        }
        if (sprite.anims && typeof sprite.anims.play === 'function') {
            const animKey = player.data.running
                ? `${player.data.direction}_run`
                : `${player.data.direction}_idle`;
            if (!sprite.anims.isPlaying || sprite.anims.currentAnim?.key !== animKey) {
                sprite.anims.play(animKey);
            }
        }
    }

    getPlayer(playerId: string): RemotePlayer | undefined {
        return this.players.get(playerId);
    }

    getAllPlayers(): RemotePlayer[] {
        return Array.from(this.players.values());
    }

    getCount(): number {
        return this.players.size;
    }

    clear(): void {
        for (const player of this.players.values()) {
            if (player.sprite && typeof player.sprite.destroy === 'function') {
                player.sprite.destroy();
            }
        }
        this.players.clear();
    }
}

interface RemotePlayer {
    data: RemotePlayerData;
    sprite: any;
    renderState: RenderState;
    history: PositionSample[];
}
