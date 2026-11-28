import { useCallback } from 'react';
import { Alert } from 'react-native';
import { useTranslation } from '../i18n';
import { leagueService } from '../services/leagueService';
import { extractError } from '../utils/errors';
import { usePremium } from './PremiumContext';

const CHANGE_DAYS = 7;

/** Confirms and makes a read-only league the active one (free plan, once every 7 days). */
export function useActivateLeague(onDone: () => void) {
  const { t } = useTranslation();
  const { refresh } = usePremium();

  return useCallback(
    (leagueId: number, leagueName: string) => {
      Alert.alert(t('premium.makeActiveTitle'), t('premium.makeActiveText', { name: leagueName, days: CHANGE_DAYS }), [
        { text: t('common.cancel'), style: 'cancel' },
        {
          text: t('premium.makeActiveConfirm'),
          onPress: async () => {
            try {
              await leagueService.activate(leagueId);
              await refresh();
              onDone();
            } catch (e) {
              Alert.alert(t('common.error'), extractError(e));
            }
          },
        },
      ]);
    },
    [onDone, refresh, t]
  );
}
