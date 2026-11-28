import { useCallback } from 'react';
import { Alert } from 'react-native';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useTranslation } from '../i18n';
import type { RootStackParamList } from '../navigation/types';
import { extractError, isPremiumRequired } from '../utils/errors';

/**
 * Returns a handler for API errors: if the free plan limit was hit, offers the premium paywall
 * and returns true; otherwise returns false so the caller shows its usual error.
 */
export function usePremiumGate() {
  const { t } = useTranslation();
  const navigation = useNavigation<NativeStackNavigationProp<RootStackParamList>>();

  return useCallback(
    (e: unknown): boolean => {
      if (!isPremiumRequired(e)) return false;
      Alert.alert(t('premium.requiredTitle'), extractError(e), [
        { text: t('premium.later'), style: 'cancel' },
        { text: t('premium.subscribe'), onPress: () => navigation.navigate('Premium') },
      ]);
      return true;
    },
    [navigation, t]
  );
}
