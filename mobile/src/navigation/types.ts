export type RootStackParamList = {
  MainTabs: undefined;
  MatchDetail: { matchId: number };
  LeagueDetail: { leagueId: number };
  Notifications: undefined;
};

export type MatchesStackParamList = {
  MatchesList: undefined;
  MatchDetail: { matchId: number };
};

export type LeaguesStackParamList = {
  LeaguesList: undefined;
  LeagueDetail: { leagueId: number };
};
