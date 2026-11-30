import { useCallback } from 'react';
import { Alert } from 'react-native';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useTranslation } from '../i18n';
import { friendService } from '../services/friendService';
import { extractError } from '../utils/errors';
import type { LeaderboardEntry } from '../types';
import type { RootStackParamList } from '../navigation/types';

/**
 * Tap on a ranking row: a friend opens their profile; anyone else can be added as a friend
 * (or a pending request answered). Your own row, deleted and blocked accounts do nothing.
 */
export function usePlayerTap(onChanged?: () => void) {
  const { t } = useTranslation();
  const navigation = useNavigation<NativeStackNavigationProp<RootStackParamList>>();

  return useCallback(
    (entry: LeaderboardEntry) => {
      const profile = () => navigation.navigate('FriendProfile', { userId: entry.userId });
      const name = entry.username;
      switch (entry.relation) {
        case 'FRIEND':
          profile();
          return;
        case 'NONE':
          Alert.alert(t('friends.addTitle', { username: name }), t('friends.addQuestion'), [
            { text: t('common.cancel'), style: 'cancel' },
            { text: t('friends.viewProfile'), onPress: profile },
            {
              text: t('friends.addAction'),
              onPress: async () => {
                try {
                  await friendService.sendRequest({ userId: entry.userId });
                  Alert.alert(t('common.sent'), t('friends.requestSent', { username: name }));
                  onChanged?.();
                } catch (e) {
                  Alert.alert(t('common.error'), extractError(e));
                }
              },
            },
          ]);
          return;
        case 'OUTGOING':
          Alert.alert(name, t('friends.pendingOutgoing'), [
            { text: t('common.ok'), style: 'cancel' },
            { text: t('friends.viewProfile'), onPress: profile },
          ]);
          return;
        case 'INCOMING':
          Alert.alert(name, t('friends.pendingIncoming', { username: name }), [
            { text: t('common.cancel'), style: 'cancel' },
            { text: t('friends.viewProfile'), onPress: profile },
            {
              text: t('friends.acceptAction'),
              onPress: async () => {
                try {
                  if (entry.friendRequestId) await friendService.acceptRequest(entry.friendRequestId);
                  Alert.alert(t('common.sent'), t('friends.accepted', { username: name }));
                  onChanged?.();
                } catch (e) {
                  Alert.alert(t('common.error'), extractError(e));
                }
              },
            },
          ]);
          return;
        default:
          // SELF, UNAVAILABLE (deleted / blocked) or an old server without relations
          return;
      }
    },
    [navigation, onChanged, t]
  );
}

/** Small hint at the end of a ranking row. */
export function relationIcon(relation?: LeaderboardEntry['relation']):
  | 'chevron-forward'
  | 'person-add-outline'
  | 'time-outline'
  | 'mail-unread-outline'
  | null {
  switch (relation) {
    case 'FRIEND':
      return 'chevron-forward';
    case 'NONE':
      return 'person-add-outline';
    case 'OUTGOING':
      return 'time-outline';
    case 'INCOMING':
      return 'mail-unread-outline';
    default:
      return null;
  }
}
