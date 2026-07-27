export type RootStackParamList = {
  MainTabs: undefined;
  MatchDetail: { matchId: number };
  LeagueDetail: { leagueId: number };
  Notifications: undefined;
  AddFriend: undefined;
  FriendRequests: undefined;
  Friends: undefined;
  FriendProfile: { userId: number };
  LeagueInviteFriends: {
    leagueId?: number;
    leagueName?: string;
    preselectedFriendId?: number;
  };
  IncomingLeagueInvitations: undefined;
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
  MatchDetail: { matchId: number };
};

export type LeaguesStackParamList = {
  LeaguesList: undefined;
  LeagueDetail: { leagueId: number };
};
