import { Client, Room } from "colyseus";
import { PlayerState, RaceState } from "../schema/RaceState";

interface JoinOptions {
  roomCode?: string;
  playerId: string;
  displayName?: string;
  countryCode?: string;
  carId?: string;
  colorHex?: string;
  trackId?: string;
  weather?: string;
  laps?: number;
}

export class UltimateRaceRoom extends Room<RaceState> {
  maxClients = 8;

  onCreate(options: JoinOptions) {
    const state = new RaceState();
    state.roomCode = (options.roomCode || this.generateCode()).toUpperCase();
    state.trackId = options.trackId || "city_highway";
    state.weather = options.weather || "DAY";
    state.laps = Math.min(5, Math.max(1, options.laps || 3));
    state.status = "WAITING";
    this.setState(state);

    this.onMessage("ready", (client, ready: boolean) => {
      const p = this.state.players.get(client.sessionId);
      if (p) p.ready = Boolean(ready);
    });

    this.onMessage("start_race", (client) => {
      const p = this.state.players.get(client.sessionId);
      if (!p || p.playerId !== this.state.hostId) return;
      if (this.state.players.size < 2) return;
      this.state.status = "RACING";
      this.lock();
    });

    this.onMessage("telemetry", (client, data: any) => {
      const p = this.state.players.get(client.sessionId);
      if (!p || this.state.status !== "RACING") return;
      const now = Date.now();
      const speed = Math.max(0, Math.min(450, Number(data.speedKmh) || 0));
      const lap = Math.max(1, Math.min(this.state.laps + 1, Number(data.lap) || 1));
      const progress = Math.max(0, Math.min(100, Number(data.progress) || 0));
      const lateral = Math.max(-1.2, Math.min(1.2, Number(data.lateral) || 0));

      // Server-side anti-cheat speed & lap validation
      p.speedKmh = speed;
      p.lap = lap;
      p.progress = progress;
      p.lateral = lateral;
      p.nitro = Boolean(data.nitro);
      p.lastUpdateMs = now;

      if (data.finished && !p.finished) {
        const finMs = Math.max(5000, Number(data.finishTimeMs) || 5000);
        p.finished = true;
        p.finishTimeMs = finMs;
      }
    });

    this.onMessage("ping", (client) => {
      client.send("pong", { serverTime: Date.now() });
    });
  }

  onJoin(client: Client, options: JoinOptions) {
    const p = new PlayerState();
    p.playerId = options.playerId || client.sessionId;
    p.displayName = (options.displayName || "Racer").slice(0, 24);
    p.countryCode = (options.countryCode || "US").slice(0, 4);
    p.carId = options.carId || "apex_gt";
    p.colorHex = options.colorHex || "#FF2A4B";
    p.connected = true;
    if (!this.state.hostId) {
      this.state.hostId = p.playerId;
      p.ready = true;
    }
    this.state.players.set(client.sessionId, p);
  }

  async onLeave(client: Client, consented: boolean) {
    const p = this.state.players.get(client.sessionId);
    if (!p) return;
    p.connected = false;
    try {
      if (consented) throw new Error("Consented leave");
      // Allow 20s reconnection window on internet drop
      await this.allowReconnection(client, 20);
      p.connected = true;
    } catch {
      this.state.players.delete(client.sessionId);
      if (p.playerId === this.state.hostId) {
        const next = Array.from(this.state.players.values())[0];
        this.state.hostId = next ? next.playerId : "";
      }
    }
  }

  private generateCode(): string {
    const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    return Array.from({ length: 6 }, () => chars[Math.floor(Math.random() * chars.length)]).join("");
  }
}
