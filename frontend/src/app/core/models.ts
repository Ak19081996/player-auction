export type Stage = 'WHEEL' | 'PHOTO' | 'CARD' | 'SOLD';

export interface PlayerDetails {
  name: string;
  role: string;
  age: number | null;
  batting: string;
  bowling: string;
  basePrice: number;
  photo: string | null;
}
export interface Player extends PlayerDetails {
  id: string;
}

export interface TeamDetails {
  name: string;
  color: string;
}
export interface Team extends TeamDetails {
  id: string;
}

/** One player's outcome. The team is null when nobody bid. */
export interface Result {
  player: string;
  team: string | null;
  price: number;
}

export interface LeagueDetails {
  name: string;
  season: string;
  format: string;
  venue: string;
  auctionDate: string | null;
  startDate: string | null;
  organiser: string;
  phone: string;
  logo: string | null;
}

export interface AuctionSetup {
  /** How many numbers go on the wheel. Null means as many as are registered. */
  totalPlayers: number | null;
  purse: number;
  squadSize: number;
}

export interface League extends LeagueDetails, AuctionSetup {
  id: string;
  version: number;
  stage: Stage;
  picked: string | null;
  players: Player[];
  teams: Team[];
  results: Result[];
}

export interface LeagueSummary {
  id: string;
  name: string;
  season: string;
  format: string;
  venue: string;
  auctionDate: string | null;
  logo: string | null;
  players: number;
  teams: number;
  status: string;
}

export interface Session {
  email: string | null;
  allowSignup: boolean;
}

export const ROLES = ['Batter', 'Bowler', 'All-rounder', 'Wicketkeeper'];
export const BATTING = ['Right-hand', 'Left-hand'];
export const BOWLING = ['Right-arm pace', 'Left-arm pace', 'Right-arm spin', 'Left-arm spin', 'Does not bowl'];
export const FORMATS = ['T10', 'T20', '40 overs', '50 overs', 'Tennis ball'];
export const TEAM_COLORS = ['#1a6fd1', '#c2500c', '#1b8548', '#8a3fb5', '#7d1f3f', '#3d4a54', '#6b5200', '#2d5a2a'];
