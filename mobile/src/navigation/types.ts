export type RootStackParamList = {
  MainTabs: undefined;
  MatchDetail: { matchId: number; couponMode?: boolean };
  LeagueDetail: { leagueId: number };
  Notifications: undefined;
  AddFriend: undefined;
  FriendRequests: undefined;
  Friends: undefined;
  FriendProfile: { userId: number };
  FriendCoupons: { userId: number; username: string };
  LeagueInviteFriends: {
    leagueId?: number;
    leagueName?: string;
    preselectedFriendId?: number;
  };
  IncomingLeagueInvitations: undefined;
  Settings: undefined;
  Premium: undefined;
  MyStats: undefined;
  DeleteAccount: undefined;
  About: undefined;
  Support: undefined;
  Tour: undefined;
  CouponMatches: {
    context: import('../types').CouponContext;
    leagueId?: number;
    leagueName: string;
  };
};

export type MatchesStackParamList = {
  MatchesList:
    | {
        context?: import('../types').CouponContext;
        leagueId?: number;
        leagueName?: string;
      }
    | undefined;
  MatchDetail: { matchId: number; couponMode?: boolean };
};

export type LeaguesStackParamList = {
  LeaguesList: undefined;
  LeagueDetail: { leagueId: number };
};
