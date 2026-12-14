import express from "express";
import cors from "cors";
import { createServer, IncomingMessage } from "http";
import { Duplex } from "stream";
import { Server } from "colyseus";
import { WebSocketTransport } from "@colyseus/ws-transport";
import { WebSocketServer, WebSocket } from "ws";
import { UltimateRaceRoom } from "./rooms/RaceRoom";

const port = Number(process.env.PORT || 2567);
const app = express();
app.use(cors());
app.use(express.json());

interface BridgePlayer {
  ws: WebSocket;
  playerId: string;
  displayName: string;
  roomCode: string;
  lap: number;
  progress: number;
  lateral: number;
  speedKmh: number;
  nitro: boolean;
  finished: boolean;
  finishTimeMs: number;
}

const bridgeRooms = new Map<string, Map<string, BridgePlayer>>();

app.get("/health", (_req, res) => {
  res.json({
    ok: true,
    service: "ultimate-racing-3d-colyseus",
    activeBridgeRooms: bridgeRooms.size,
  });
});

class RoutedWebSocketTransport extends WebSocketTransport {
  public handleRawUpgrade(request: IncomingMessage, socket: Duplex, head: Buffer) {
    this.wss.handleUpgrade(request, socket as Parameters<typeof this.wss.handleUpgrade>[1], head, (ws) => {
      this.wss.emit("connection", ws, request);
    });
  }
}

const server = createServer(app);
const transport = new RoutedWebSocketTransport({ noServer: true, pingInterval: 0 });
(transport as unknown as { server: typeof server }).server = server;

const gameServer = new Server({ transport });

gameServer.define("ultimate_race", UltimateRaceRoom);

// JSON WebSocket endpoint on /ws matching Android ColyseusClient telemetry protocol
const wss = new WebSocketServer({ noServer: true });

server.on("upgrade", (request, socket, head) => {
  const urlPath = request.url || "/";
  if (urlPath === "/ws" || urlPath.startsWith("/ws?")) {
    wss.handleUpgrade(request, socket, head, (ws) => {
      wss.emit("connection", ws, request);
    });
  } else {
    transport.handleRawUpgrade(request, socket, head);
  }
});
wss.on("connection", (ws) => {
  let current: BridgePlayer | null = null;

  ws.on("message", (raw) => {
    try {
      const msg = JSON.parse(raw.toString());
      if (msg.type === "ping") {
        ws.send(JSON.stringify({ type: "pong", serverTime: Date.now() }));
        return;
      }

      if (msg.type === "join_room") {
        const roomCode = String(msg.roomCode || "DEFAULT").toUpperCase().slice(0, 12);
        const playerId = String(msg.playerId || "").slice(0, 64);
        if (!playerId) return;

        let room = bridgeRooms.get(roomCode);
        if (!room) {
          room = new Map();
          bridgeRooms.set(roomCode, room);
        }
        if (room.size >= 8 && !room.has(playerId)) {
          ws.send(JSON.stringify({ type: "error", reason: "Room full (8/8)" }));
          return;
        }
        current = {
          ws,
          playerId,
          displayName: String(msg.displayName || "Racer").slice(0, 24),
          roomCode,
          lap: 1,
          progress: 0,
          lateral: 0,
          speedKmh: 0,
          nitro: false,
          finished: false,
          finishTimeMs: 0,
        };
        room.set(playerId, current);
        ws.send(JSON.stringify({ type: "room_joined", roomCode, players: room.size }));
        return;
      }

      if (msg.type === "telemetry" && current) {
        current.lap = Math.max(1, Math.min(10, Number(msg.lap) || 1));
        current.progress = Math.max(0, Math.min(100, Number(msg.progress) || 0));
        current.lateral = Math.max(-2, Math.min(2, Number(msg.lateral) || 0));
        current.speedKmh = Math.max(0, Math.min(450, Number(msg.speedKmh) || 0));
        current.nitro = Boolean(msg.nitro);
        current.finished = Boolean(msg.finished);
        current.finishTimeMs = Math.max(0, Number(msg.finishTimeMs) || 0);

        const room = bridgeRooms.get(current.roomCode);
        if (!room) return;
        const snapshot = Array.from(room.values()).map((p) => ({
          playerId: p.playerId,
          displayName: p.displayName,
          lap: p.lap,
          progress: p.progress,
          lateral: p.lateral,
          speedKmh: p.speedKmh,
          nitro: p.nitro,
          finished: p.finished,
          finishTimeMs: p.finishTimeMs,
        }));
        const payload = JSON.stringify({ type: "room_state", racers: snapshot });
        room.forEach((peer) => {
          if (peer.ws.readyState === WebSocket.OPEN) {
            peer.ws.send(payload);
          }
        });
      }
    } catch {
      // Ignore malformed packets
    }
  });

  ws.on("close", () => {
    if (!current) return;
    const room = bridgeRooms.get(current.roomCode);
    if (room) {
      room.delete(current.playerId);
      if (room.size === 0) bridgeRooms.delete(current.roomCode);
    }
  });
});

gameServer.listen(port).then(() => {
  console.log(`Ultimate Racing 3D Colyseus & /ws server listening on ws://localhost:${port}`);
});
