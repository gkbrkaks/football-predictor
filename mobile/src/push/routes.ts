import { navigationRef } from './navigationRef';
import type { PushData } from './push';

const num = (v?: string) => (v != null && v !== '' && !Number.isNaN(Number(v)) ? Number(v) : undefined);

/** Opens the screen that belongs to a notification (same mapping for push taps and banners). */
export function openForNotification(data: PushData): boolean {
  if (!navigationRef.isReady()) return false;
  const leagueId = num(data.leagueId);
  switch (data.type) {
    case 'MATCH_RESULT':
      navigationRef.navigate('MainTabs', { screen: 'MyPredictions' } as never);
      return true;
    case 'CREDIT_REFILL':
    case 'DAILY_REMINDER':
      navigationRef.navigate('MainTabs', { screen: 'Home' } as never);
      return true;
    case 'FRIEND_REQUEST':
      navigationRef.navigate('FriendRequests');
      return true;
    case 'FRIEND_ACCEPTED': {
      const userId = num(data.friendUserId);
      if (userId) navigationRef.navigate('FriendProfile', { userId });
      else navigationRef.navigate('Friends');
      return true;
    }
    case 'FOLLOWED_COUPON': {
      const userId = num(data.userId);
      if (userId) {
        navigationRef.navigate('FriendCoupons', { userId, username: data.username ?? '' });
        return true;
      }
      break;
    }
    case 'LEAGUE_INVITATION':
      navigationRef.navigate('IncomingLeagueInvitations');
      return true;
    case 'LEAGUE_INVITE':
    case 'LEAGUE_INVITATION_ACCEPTED':
    case 'LEAGUE_INVITATION_REJECTED':
    case 'LEAGUE_OWNERSHIP':
      if (leagueId) {
        navigationRef.navigate('LeagueDetail', { leagueId });
        return true;
      }
      break;
  }
  navigationRef.navigate('Notifications');
  return true;
}
