export type PredictionPick = 'H' | 'D' | 'A';
export type MatchStatus = 'SCHEDULED' | 'LIVE' | 'FINISHED' | 'CANCELLED';

export interface User {
  id: number;
  username: string;
  email: string;
  totalPoints: number;
  rank: number | null;
}

export interface Match {
  id: number;
  homeTeam: string;
  awayTeam: string;
  kickoffAt: string;
  status: MatchStatus;
  homeScore: number | null;
  awayScore: number | null;
  result: PredictionPick | null;
  userPick: PredictionPick | null;
  predictionLocked: boolean;
  submitted: boolean;
}

export interface Prediction {
  id: number;
  matchId: number;
  homeTeam: string;
  awayTeam: string;
  pick: PredictionPick;
  points: number;
  submitted: boolean;
  scored: boolean;
  locked: boolean;
  createdAt: string;
}

export interface LeaderboardEntry {
  rank: number;
  userId: number;
  username: string;
  totalPoints: number;
}

export interface AuthResponse {
  token: string;
  user: User;
}
