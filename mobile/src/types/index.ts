export type PredictionPick = 'H' | 'D' | 'A';
export type MatchStatus = 'SCHEDULED' | 'LIVE' | 'FINISHED' | 'CANCELLED';
export type LeagueType = 'GLOBAL' | 'PUBLIC' | 'PRIVATE';
export type LeagueMemberRole = 'OWNER' | 'ADMIN' | 'MEMBER';
export type PeriodType = 'WEEKLY' | 'MONTHLY' | 'ALL_TIME';
export type FriendshipStatus = 'PENDING' | 'ACCEPTED' | 'BLOCKED';
export type NotificationType =
  | 'MATCH_RESULT'
  | 'LEAGUE_INVITE'
  | 'ACHIEVEMENT'
  | 'FRIEND_REQUEST'
  | 'WEEKLY_BONUS'
  | 'SEASON_REWARD';

export interface User {
  id: number;
  username: string;
  email: string;
  totalPoints: number;
  rank: number | null;
  xp: number;
  level: number;
}

export interface UserStats {
  totalPredictions: number;
  correctPredictions: number;
  exactScorePredictions: number;
  totalPointsEarned: number;
  currentStreak: number;
  bestStreak: number;
  weeklyBonuses: number;
  accuracyRate: number;
}

export interface Achievement {
  id: number;
  code: string;
  name: string;
  description: string;
  category: string;
  xpReward: number;
  icon: string | null;
  earned: boolean;
  earnedAt: string | null;
}

export interface Badge {
  id: number;
  code: string;
  name: string;
  description: string;
  tier: string;
  icon: string | null;
  earnedAt: string;
}

export interface UserProfile {
  id: number;
  username: string;
  email: string;
  avatarUrl: string | null;
  xp: number;
  level: number;
  totalPoints: number;
  rank: number | null;
  stats: UserStats;
  achievements: Achievement[];
  badges: Badge[];
  memberSince: string;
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
  predictedHomeScore: number | null;
  predictedAwayScore: number | null;
  matchHomeScore: number | null;
  matchAwayScore: number | null;
  matchResult: PredictionPick | null;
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

export interface LeaderboardMe {
  rank: number | null;
  totalPoints: number;
  leagueId: number;
  periodType: PeriodType;
  periodKey: string;
}

export interface League {
  id: number;
  name: string;
  description: string | null;
  season: string;
  leagueType: LeagueType;
  inviteCode: string | null;
  memberCount: number;
  maxMembers: number;
  myRole: LeagueMemberRole | null;
  ownerId: number | null;
  ownerUsername: string | null;
  createdAt: string;
}

export interface LeagueMember {
  userId: number;
  username: string;
  role: LeagueMemberRole;
  totalPoints: number;
  rank: number | null;
  joinedAt: string;
}

export interface Season {
  id: number;
  name: string;
  startDate: string;
  endDate: string;
  active: boolean;
}

export interface SeasonReward {
  id: number;
  rankFrom: number;
  rankTo: number;
  rewardType: string;
  title: string;
  description: string | null;
  xpAmount: number;
  badgeCode: string | null;
}

export interface Notification {
  id: number;
  type: NotificationType;
  title: string;
  body: string | null;
  dataJson: string | null;
  read: boolean;
  createdAt: string;
}

export interface Friend {
  friendshipId: number;
  userId: number;
  username: string;
  status: FriendshipStatus;
  incoming: boolean;
  createdAt: string;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface BatchSubmitResponse {
  submittedCount: number;
  predictions: Prediction[];
}
