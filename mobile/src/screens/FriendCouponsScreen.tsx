import { useCallback, useEffect, useMemo, useState } from 'react';
import { FlatList, RefreshControl, StyleSheet, Text, View } from 'react-native';
import { useRoute, type RouteProp } from '@react-navigation/native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { spacing, useTheme } from '../theme';
import { EmptyState, LoadingScreen } from '../components/ui';
import { friendService } from '../services/friendService';
import { extractError } from '../utils/errors';
import type { Coupon } from '../types';
import type { RootStackParamList } from '../navigation/types';
import { CouponCard, createStyles as createCouponStyles } from './MyPredictionsScreen';

/** Premium: a friend's coupons of the last 30 days (global league and leagues you share). */
export function FriendCouponsScreen() {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createCouponStyles(colors), [colors]);
  const own = useMemo(() => createStyles(colors), [colors]);
  const { userId, username } = useRoute<RouteProp<RootStackParamList, 'FriendCoupons'>>().params;
  const [coupons, setCoupons] = useState<Coupon[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    try {
      const { data } = await friendService.coupons(userId);
      setCoupons(data);
      setError(null);
    } catch (e) {
      setError(extractError(e));
    } finally {
      setLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    load();
  }, [load]);

  if (loading) return <LoadingScreen />;

  return (
    <FlatList
      style={{ flex: 1, backgroundColor: colors.background }}
      contentContainerStyle={{ padding: spacing.lg, paddingBottom: spacing.xxxl, gap: spacing.md }}
      data={coupons}
      keyExtractor={(c) => String(c.id)}
      refreshControl={<RefreshControl refreshing={false} onRefresh={load} tintColor={colors.primary} />}
      ListHeaderComponent={
        <View style={own.header}>
          <Ionicons name="eye-outline" size={16} color={colors.textSecondary} />
          <Text style={own.headerText}>{t('friendCoupons.hint', { username })}</Text>
        </View>
      }
      ListEmptyComponent={<EmptyState title={error ?? t('friendCoupons.empty')} />}
      renderItem={({ item }) => <CouponCard item={item} styles={styles} />}
    />
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    header: { flexDirection: 'row', gap: 6, alignItems: 'flex-start', marginBottom: spacing.xs },
    headerText: { flex: 1, color: colors.textSecondary, fontSize: 13, lineHeight: 18 },
  });
}
