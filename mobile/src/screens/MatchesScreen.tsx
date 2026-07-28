import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  SectionList,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { CompactMatchRow } from '../components/CompactMatchRow';
import { CouponBottomSheet } from '../components/CouponBottomSheet';
import { useCouponSubmit } from '../hooks/useCouponSubmit';
import { demoService, type DemoStatus } from '../services/demoService';
import { matchService } from '../services/matchService';
import { initCouponDraft, useCouponDraft } from '../stores/couponDraft';
import type { CouponContext, Match, OddsOption } from '../types';
import type { MatchesStackParamList, RootStackParamList } from '../navigation/types';
import { oddsOptionToSelection } from '../utils/couponSelection';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';

type Route = RouteProp<MatchesStackParamList & RootStackParamList, 'MatchesList' | 'CouponMatches'>;

type MatchSection = {
  title: string;
  data: Match[];
};

export function MatchesScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<MatchesStackParamList>>();
  const route = useRoute<Route>();
  const { t, dateLocale } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const params = route.params ?? {};
  const context: CouponContext = params.context ?? 'GLOBAL';
  const leagueId = params.leagueId;
  const leagueName = params.leagueName ?? t('common.globalLeague');

  const { selections, stake, setStake, upsertSelection, removeSelection, pendingCount } =
    useCouponDraft();
  const {
    credits,
    loadCredits,
    submitting,
    submit,
    stakeValid,
    totalOdds,
    potentialPoints,
    parsedStake,
  } = useCouponSubmit();

  const [matches, setMatches] = useState<Match[]>([]);
  const [demoStatus, setDemoStatus] = useState<DemoStatus | null>(null);
  const [loading, setLoading] = useState(true);

  const canBet = !demoStatus?.enabled || demoStatus.phase === 'BETTING';

  useEffect(() => {
    initCouponDraft({ context, leagueId, leagueName });
  }, [context, leagueId, leagueName]);

  const refreshStatus = useCallback(async () => {
    const demoRes = await demoService.status();
    setDemoStatus(demoRes.data);
    return demoRes.data;
  }, []);

  const loadMatches = useCallback(async () => {
    const status = await refreshStatus();
    await loadCredits();
    if (status.enabled && status.phase !== 'BETTING') {
      setMatches([]);
      return;
    }
    const { data } = await matchService.list('SCHEDULED');
    const cutoff = Date.now() + 72 * 60 * 60 * 1000;
    setMatches(
      data.filter(
        (m) => m.status !== 'FINISHED' && new Date(m.kickoffAt).getTime() <= cutoff
      )
    );
  }, [refreshStatus, loadCredits]);

  useEffect(() => {
    loadMatches().finally(() => setLoading(false));
    const interval = setInterval(loadMatches, 15_000);
    return () => clearInterval(interval);
  }, [loadMatches]);

  const sections = useMemo((): MatchSection[] => {
    const groups = new Map<string, Match[]>();
    for (const match of matches) {
      const day = new Date(match.kickoffAt).toLocaleDateString(dateLocale, {
        weekday: 'short',
        day: 'numeric',
        month: 'short',
      });
      const time = new Date(match.kickoffAt).toLocaleTimeString(dateLocale, {
        hour: '2-digit',
        minute: '2-digit',
      });
      const key = `${day} · ${time}`;
      const list = groups.get(key) ?? [];
      list.push(match);
      groups.set(key, list);
    }
    return Array.from(groups.entries()).map(([title, data]) => ({ title, data }));
  }, [matches, dateLocale]);

  const handleSelectMl = (match: Match, option: OddsOption) => {
    if (match.predictionLocked || match.submitted) return;
    upsertSelection(oddsOptionToSelection(match.id, match.homeTeam, match.awayTeam, option));
  };

  const handleConfirm = async () => {
    if (!canBet) {
      Alert.alert(t('common.waiting'), demoStatus?.message ?? t('matches.cannotPlay'));
      return;
    }
    const ok = await submit();
    if (ok) {
      await loadMatches();
    }
  };

  const listPaddingBottom = pendingCount > 0 ? 88 : spacing.lg;

  return (
    <View style={styles.container}>
      <View style={styles.header}>
        <Text style={styles.headerTitle}>{leagueName}</Text>
        {credits != null && (
          <Text style={styles.headerBalance}>
            {t('matches.balance')}: {credits.credits}
          </Text>
        )}
      </View>

      {demoStatus?.enabled && (
        <View style={[styles.banner, !canBet && styles.bannerWaiting]}>
          <Text style={styles.bannerText}>{demoStatus.message}</Text>
        </View>
      )}

      {loading ? (
        <ActivityIndicator size="large" color={colors.primary} style={{ marginTop: 24 }} />
      ) : !canBet ? (
        <View style={styles.waitBox}>
          <Text style={styles.waitTitle}>{t('matches.couponClosed')}</Text>
          <Text style={styles.waitText}>{t('matches.couponClosedHint')}</Text>
        </View>
      ) : matches.length === 0 ? (
        <Text style={styles.empty}>{t('matches.noMatches')}</Text>
      ) : (
        <SectionList
          sections={sections}
          keyExtractor={(m) => String(m.id)}
          contentContainerStyle={{ paddingBottom: listPaddingBottom }}
          stickySectionHeadersEnabled
          renderSectionHeader={({ section }) => (
            <View style={styles.sectionHeader}>
              <Text style={styles.sectionTitle}>{section.title}</Text>
            </View>
          )}
          renderItem={({ item }) => (
            <CompactMatchRow
              match={item}
              selectedSelection={selections[item.id]}
              onSelectMl={(option) => handleSelectMl(item, option)}
              onOpenDetail={() =>
                navigation.navigate('MatchDetail', { matchId: item.id, couponMode: true })
              }
            />
          )}
        />
      )}

      {canBet && pendingCount > 0 && (
        <CouponBottomSheet
          selections={Object.values(selections)}
          credits={credits}
          stake={stake}
          totalOdds={totalOdds}
          potentialPoints={potentialPoints}
          parsedStake={parsedStake}
          stakeValid={stakeValid}
          submitting={submitting}
          onStakeChange={setStake}
          onRemove={removeSelection}
          onConfirm={handleConfirm}
        />
      )}
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    container: { flex: 1, backgroundColor: colors.background },
    header: {
      backgroundColor: colors.primary,
      paddingHorizontal: spacing.lg,
      paddingVertical: spacing.md,
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
    },
    headerTitle: { color: colors.textInverse, fontWeight: '800', fontSize: 16, flex: 1 },
    headerBalance: { color: 'rgba(255,255,255,0.85)', fontWeight: '600', fontSize: 12 },
    banner: {
      backgroundColor: colors.successBg,
      padding: spacing.sm,
      marginHorizontal: spacing.md,
      marginTop: spacing.sm,
      borderRadius: radius.md,
    },
    bannerWaiting: { backgroundColor: colors.warningBg },
    bannerText: { color: colors.primary, fontWeight: '600', textAlign: 'center', fontSize: 13 },
    sectionHeader: {
      backgroundColor: colors.background,
      paddingHorizontal: spacing.md,
      paddingVertical: spacing.sm,
      borderBottomWidth: 1,
      borderBottomColor: colors.borderLight,
    },
    sectionTitle: { fontSize: 12, fontWeight: '700', color: colors.textMuted },
    waitBox: {
      margin: spacing.lg,
      padding: spacing.lg,
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
    },
    waitTitle: { fontSize: 18, fontWeight: '700', marginBottom: spacing.sm, color: colors.text },
    waitText: { color: colors.textSecondary, lineHeight: 22 },
    empty: { color: colors.textLight, marginTop: spacing.xxl, textAlign: 'center' },
  });
