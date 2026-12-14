import { MapSchema, Schema, type } from "@colyseus/schema";

export class PlayerState extends Schema {
  @type("string") playerId: string = "";
  @type("string") displayName: string = "Racer";
  @type("string") countryCode: string = "US";
  @type("string") carId: string = "apex_gt";
  @type("string") colorHex: string = "#FF2A4B";
  @type("boolean") ready: boolean = false;
  @type("boolean") connected: boolean = true;
  @type("number") lap: number = 1;
  @type("number") progress: number = 0;
  @type("number") lateral: number = 0;
  @type("number") speedKmh: number = 0;
  @type("boolean") nitro: boolean = false;
  @type("boolean") finished: boolean = false;
  @type("number") finishTimeMs: number = 0;
  @type("number") lastUpdateMs: number = 0;
}

export class RaceState extends Schema {
  @type("string") roomCode: string = "";
  @type("string") hostId: string = "";
  @type("string") trackId: string = "city_highway";
  @type("string") weather: string = "DAY";
  @type("number") laps: number = 3;
  @type("string") status: string = "WAITING";
  @type({ map: PlayerState }) players = new MapSchema<PlayerState>();
}
