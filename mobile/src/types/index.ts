export type PredictionPick = 'H' | 'D' | 'A';
export type CouponContext = 'GLOBAL' | 'PRIVATE_LEAGUE' | 'PUBLIC_LEAGUE';
export type CouponStatus = 'SUBMITTED' | 'LOCKED' | 'SCORED';
export type MatchStatus = 'SCHEDULED' | 'LIVE' | 'FINISHED' | 'POSTPONED' | 'CANCELLED' | 'ABANDONED';
export type SettlementResult = 'WON' | 'LOST' | 'PUSH' | 'VOID' | 'HALF_WON' | 'HALF_LOST';
export type LeagueType = 'GLOBAL' | 'PUBLIC' | 'PRIVATE';
export type LeagueMemberRole = 'OWNER' | 'ADMIN' | 'MEMBER';
export type PeriodType = 'WEEKLY' | 'MONTHLY' | 'ALL_TIME';
export type FriendshipStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'CANCELLED';
export type FriendRequestStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'CANCELLED';
export type LeagueInvitationStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'EXPIRED' | 'CANCELLED';
export type NotificationType =
  | 'MATCH_RESULT'
  | 'LEAGUE_INVITE'
  | 'ACHIEVEMENT'
  | 'FRIEND_REQUEST'
  | 'FRIEND_ACCEPTED'
  | 'LEAGUE_INVITATION'
  | 'LEAGUE_INVITATION_ACCEPTED'
  | 'LEAGUE_INVITATION_REJECTED'
  | 'WEEKLY_BONUS'
  | 'SEASON_REWARD'
  | 'SYSTEM'
  | 'FOLLOWED_COUPON';

export interface User {
  id: number;
  username: string;
  email: string;
  totalPoints: number;
  rank: number | null;
  xp: number;
  level: number;
  /** false: show the one-time "no real money" info screen. */
  disclaimerAccepted?: boolean;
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
  mlOdds?: MlOddsSummary | null;
  competitionName?: string | null;
  competitionCountry?: string | null;
  competitionId?: string | null;
  competitionLogo?: string | null;
  competitionFlag?: string | null;
  /** Position in the configured league list (lower first). */
  competitionOrder?: number | null;
  homeLogo?: string | null;
  awayLogo?: string | null;
}

export interface MlOddsSummary {
  home?: OddsOption | null;
  draw?: OddsOption | null;
  away?: OddsOption | null;
  marketCount: number;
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
  stakeAmount: number | null;
  createdAt: string;
}

export interface LeaderboardEntry {
  rank: number;
  userId: number;
  username: string;
  /** Premium badge next to the name. */
  premium?: boolean;
  totalPoints: number;
  /** Relation to the viewer (tap: friend -> profile, otherwise add as friend). */
  relation?: 'SELF' | 'FRIEND' | 'OUTGOING' | 'INCOMING' | 'NONE' | 'UNAVAILABLE';
  /** Pending request from this player (relation INCOMING). */
  friendRequestId?: number | null;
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
  /** Free plan over the limit after premium ended: visible, no new coupons. */
  readOnly?: boolean;
  /** Member who may leave (not the owner, not the global league). */
  canLeave?: boolean;
  /** Free plan: days without a new league after leaving; null for premium. */
  leaveCooldownDays?: number | null;
  /** Leaving keeps the other leagues of this type read-only for activeChangeDays. */
  leaveVacatesActive?: boolean;
  activeChangeDays?: number;
  /** The owner removed this user from the league. */
  removedFromLeague?: boolean;
}

export interface LeagueMember {
  userId: number;
  username: string;
  /** Premium badge next to the name. */
  premium?: boolean;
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
  relatedEntityId: number | null;
  read: boolean;
  readAt: string | null;
  createdAt: string;
}

export interface ProfileMe {
  id: number;
  username: string;
  /** Premium badge next to the name. */
  premium?: boolean;
  displayName: string | null;
  email: string;
  avatarUrl: string | null;
  publicUserCode: string;
  searchableByCode: boolean;
  /** Friends with premium may see my coupons. */
  shareCoupons?: boolean;
  friendCount: number;
  incomingFriendRequestCount: number;
  outgoingFriendRequestCount: number;
  incomingLeagueInvitationCount: number;
  unreadNotificationCount: number;
  xp: number;
  level: number;
  globalRank: number | null;
  totalPoints: number;
  memberSince: string;
  /** When the username may be changed again; null/absent = now. */
  usernameChangeAvailableAt?: string | null;
}

export interface UserSearchResult {
  id: number;
  username: string;
  displayName: string | null;
  avatarUrl: string | null;
  publicUserCode: string;
  friend: boolean;
  pendingOutgoing: boolean;
  pendingIncoming: boolean;
  blocked: boolean;
}

export interface FriendRequest {
  id: number;
  userId: number;
  username: string;
  displayName: string | null;
  avatarUrl: string | null;
  publicUserCode: string;
  status: FriendRequestStatus;
  createdAt: string;
  respondedAt: string | null;
}

export interface Friend {
  userId: number;
  username: string;
  /** Premium badge next to the name. */
  premium?: boolean;
  displayName: string | null;
  avatarUrl: string | null;
  publicUserCode: string;
  friendsSince: string | null;
}

export interface FriendProfile {
  id: number;
  username: string;
  /** Premium badge next to the name. */
  premium?: boolean;
  displayName: string | null;
  avatarUrl: string | null;
  publicUserCode: string;
  globalRank: number | null;
  totalPoints: number;
  friendCount: number;
  friend: boolean;
  pendingOutgoing: boolean;
  pendingIncoming: boolean;
  blocked: boolean;
  sharedLeagues: League[];
  friendsSince: string | null;
  /** Always true on new servers (coupons can no longer be hidden). */
  couponsShared?: boolean;
  level?: number;
  /** Coupon statistics, visible to everyone (missing on older servers). */
  stats?: PublicStats | null;
  followerCount?: number;
  /** The viewer follows this player (premium). */
  following?: boolean;
}

export interface PublicStatsPeriod {
  coupons: number;
  won: number;
  lost: number;
  pending: number;
  couponWinRate: number | null;
  pickAccuracy: number | null;
  avgWonOdds: number | null;
  bestMarketType?: string | null;
  bestMarketAccuracy?: number | null;
}

export interface PublicStats {
  last30Days: PublicStatsPeriod;
  allTime: PublicStatsPeriod;
}

export interface FollowedUser {
  userId: number;
  username: string;
  avatarUrl: string | null;
  premium: boolean;
  followedAt: string;
}

export interface LeagueInvitation {
  id: number;
  leagueId: number;
  leagueName: string;
  leagueDescription: string | null;
  inviterId: number;
  inviterUsername: string;
  inviterDisplayName: string | null;
  status: string;
  expiresAt: string;
  createdAt: string;
  expired: boolean;
}

export interface AuthResponse {
  token: string;
  user: User;
  /** Google sign-in with a new e-mail: pick a username and accept the terms, then /auth/google/complete. */
  needsProfile?: boolean;
  signupToken?: string;
  suggestedUsername?: string;
  email?: string;
}

export interface BatchSubmitResponse {
  submittedCount: number;
  stakeAmount: number;
  remainingCredits: number;
  predictions: Prediction[];
}

export interface CreditStatus {
  credits: number;
  maxCredits: number;
  minStake: number;
  leagueType?: LeagueType;
  leagueId?: number | null;
  walletId?: number;
  creditsRefreshedAt?: string;
  nextRefreshAt?: string;
  secondsUntilRefresh?: number;
}

export interface LastCouponSummary {
  couponId: number;
  stakeAmount: number;
  totalPoints: number;
  status: CouponStatus;
  selectionsCount: number;
  createdAt: string;
}

export interface LeagueCardSummary {
  leagueType: LeagueType;
  leagueId?: number;
  leagueName?: string;
  joined: boolean;
  rank?: number | null;
  creditBalance?: number;
  memberCount?: number;
  lastCoupon?: LastCouponSummary | null;
  canCreate: boolean;
  canJoin: boolean;
  readOnly?: boolean;
}

export interface HomeSummary {
  global: LeagueCardSummary;
  privateLeague: LeagueCardSummary;
  publicLeague: LeagueCardSummary;
  /** All private / public leagues (premium users can have several). */
  privateLeagues?: LeagueCardSummary[];
  publicLeagues?: LeagueCardSummary[];
  premium?: boolean;
  canAddPrivate?: boolean;
  canAddPublic?: boolean;
}

export interface PremiumLimit {
  used: number;
  /** null = unlimited */
  limit: number | null;
  canAdd: boolean;
  /** Read-only leagues of this type (premium ended). */
  readOnly?: number;
  /** When the active league may be changed again (null = now). */
  activeChangeAvailableAt?: string | null;
}

export interface PremiumStatus {
  premium: boolean;
  status: 'ACTIVE' | 'GRACE_PERIOD' | 'BILLING_RETRY' | 'PAUSED' | 'PENDING' | 'EXPIRED' | 'REVOKED' | null;
  platform: 'APPLE' | 'GOOGLE' | null;
  productId: string | null;
  plan: 'MONTHLY' | 'YEARLY' | null;
  expiresAt: string | null;
  autoRenew: boolean;
  /** Premium is currently a free trial (expiresAt = trial end). */
  inTrial?: boolean;
  /** Never subscribed before: free trial offers may be shown. */
  trialEligible?: boolean;
  billingIssue: boolean;
  accountToken: string;
  manageUrl: string | null;
  privateLeagues: PremiumLimit;
  publicLeagues: PremiumLimit;
}

export interface PremiumProducts {
  apple: string[];
  google: string[];
}

export interface CouponSelectionInput {
  matchId: number;
  pick?: PredictionPick;
  selectionKey: string;
  marketName: string;
  bookmaker: string;
  selectionLabel: string;
  outcome: string;
  lineValue?: string;
  odds: number;
  predictedHomeScore?: number;
  predictedAwayScore?: number;
}

export interface CouponSubmitRequest {
  stakeAmount: number;
  selections: CouponSelectionInput[];
}

export interface OddsOption {
  key: string;
  bookmaker: string;
  marketName: string;
  label: string;
  outcome: string;
  lineValue?: string | null;
  odds: number;
  pick?: PredictionPick | null;
  /** Price before the last change (null when unchanged). */
  previousOdds?: number | null;
}

export interface OddsMarketGroup {
  marketName: string;
  options: OddsOption[];
}

export interface MatchOdds {
  matchId: number;
  eventId: string;
  home: string;
  away: string;
  markets: OddsMarketGroup[];
}

export interface CouponSelection {
  id: number;
  matchId: number;
  homeTeam: string;
  awayTeam: string;
  pick?: PredictionPick | null;
  bookmaker?: string | null;
  marketName?: string | null;
  selectionKey?: string | null;
  selectionLabel?: string | null;
  outcome?: string | null;
  lineValue?: string | null;
  odds?: number | null;
  predictedHomeScore: number | null;
  predictedAwayScore: number | null;
  points: number;
  scored: boolean;
  settlement?: SettlementResult | null;
  /** Older servers leave these out. */
  matchStatus?: MatchStatus | null;
  homeScore?: number | null;
  awayScore?: number | null;
  htHomeScore?: number | null;
  htAwayScore?: number | null;
}

export interface Coupon {
  id: number;
  context: CouponContext;
  leagueId: number | null;
  leagueName: string;
  stakeAmount: number;
  totalPoints: number;
  /** Not yet scored: points if every open selection wins (null once scored; missing on older servers). */
  potentialPoints?: number | null;
  status: CouponStatus;
  selectionsCount: number;
  scoredCount: number;
  remainingCredits?: number;
  won?: boolean | null;
  selections: CouponSelection[];
  createdAt: string;
}

export interface CreditTransaction {
  id: number;
  amount: number;
  transactionType: string;
  description: string;
  balanceAfter: number;
  leagueId: number | null;
  createdAt: string;
}

export interface HeadToHeadSide {
  userId: number;
  username: string;
  premium: boolean;
  totalPoints: number;
  globalRank: number | null;
  settledPicks: number;
  wonPicks: number;
  hitRate: number;
  scoredCoupons: number;
  wonCoupons: number;
  couponPoints: number;
  bestWinningOdds: number | null;
}

export interface HeadToHead {
  me: HeadToHeadSide;
  friend: HeadToHeadSide;
  commonMatches: number;
  meAhead: number;
  friendAhead: number;
  draws: number;
  recent: {
    matchId: number;
    homeTeam: string;
    awayTeam: string;
    kickoffAt: string;
    homeScore: number | null;
    awayScore: number | null;
    myPick: string;
    myResult: SettlementResult;
    friendPick: string;
    friendResult: SettlementResult;
  }[];
}

/** Premium: own hit rate per bet type (GET /profile/me/market-stats). */
export interface MarketStatsRow {
  marketType: string | null;
  marketName: string | null;
  played: number;
  won: number;
  lost: number;
  refunded: number;
  pending: number;
  /** 0-100; null when nothing was settled yet */
  accuracy: number | null;
}

export interface MarketStats {
  days: number;
  since: string;
  total: MarketStatsRow;
  markets: MarketStatsRow[];
}
