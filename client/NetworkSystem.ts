type MessageHandler = (data: any) => void;

export class NetworkSystem {
    private ws: WebSocket | null = null;
    private listeners = new Map<string, Set<MessageHandler>>();
    private pendingQueue: Array<{ type: string; data: any }> = [];
    private connected = false;
    private playerId: string | null = null;
    private url: string;
    private reconnectAttempts = 0;
    private maxReconnectAttempts = 5;

    constructor(url: string) {
        this.url = url;
    }

    connect(): Promise<string> {
        return new Promise((resolve, reject) => {
            this.ws = new WebSocket(this.url);

            this.ws.onopen = () => {
                this.connected = true;
                this.reconnectAttempts = 0;
                for (const msg of this.pendingQueue) {
                    this.sendRaw(msg);
                }
                this.pendingQueue = [];
            };

            this.ws.onmessage = (event: MessageEvent) => {
                try {
                    const msg = JSON.parse(event.data);
                    if (msg.type === 'CONNECTED') {
                        this.playerId = msg.data.playerId;
                        resolve(this.playerId);
                    }
                    const handlers = this.listeners.get(msg.type);
                    if (handlers) {
                        for (const fn of handlers) {
                            fn(msg.data);
                        }
                    }
                } catch (e) {
                    console.error('[Network] Parse error:', e);
                }
            };

            this.ws.onclose = () => {
                this.connected = false;
                this.attemptReconnect();
            };

            this.ws.onerror = () => {
                reject(new Error('WebSocket connection failed'));
            };
        });
    }

    send(type: string, data: any): void {
        const msg = { type, data };
        if (!this.connected || this.ws?.readyState !== WebSocket.OPEN) {
            this.pendingQueue.push(msg);
            return;
        }
        this.sendRaw(msg);
    }

    private sendRaw(msg: { type: string; data: any }): void {
        this.ws?.send(JSON.stringify(msg));
    }

    on(type: string, handler: MessageHandler): void {
        if (!this.listeners.has(type)) {
            this.listeners.set(type, new Set());
        }
        this.listeners.get(type)!.add(handler);
    }

    off(type: string, handler: MessageHandler): void {
        this.listeners.get(type)?.delete(handler);
    }

    getPlayerId(): string | null {
        return this.playerId;
    }

    isConnected(): boolean {
        return this.connected;
    }

    close(): void {
        this.maxReconnectAttempts = 0;
        this.ws?.close();
        this.ws = null;
        this.connected = false;
        this.listeners.clear();
    }

    private attemptReconnect(): void {
        if (this.reconnectAttempts >= this.maxReconnectAttempts) return;
        this.reconnectAttempts++;
        const delay = Math.min(1000 * Math.pow(2, this.reconnectAttempts - 1), 10000);
        console.log(`[Network] Reconnecting in ${delay}ms (attempt ${this.reconnectAttempts})...`);
        setTimeout(() => {
            this.connect().catch(() => {});
        }, delay);
    }
}
