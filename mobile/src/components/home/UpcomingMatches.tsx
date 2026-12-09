import { useMemo } from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../../i18n';
import { spacing, useTheme } from '../../theme';
import { OddsButton } from '../ui/OddsButton';
import { TeamAvatar } from '../ui/TeamAvatar';
import type { Match, OddsOption } from '../../types';

/** Horizontal strip of the next matches with 1-X-2 odds. */
export function UpcomingMatches({ matches, selectedKeys, onSelect, onOpenMatch, onSeeAll }: {
  matches: Match[];
  /** selectionKey per matchId currently in the coupon draft */
  selectedKeys: Record<number, string | undefined>;
  onSelect: (match: Match, option: OddsOption) => void;
  onOpenMatch: (match: Match) => void;
  onSeeAll: () => void;
}) {
  const { colors } = useTheme();
  const { t, dateLocale } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);

  const when = (iso: string) => {
    const d = new Date(iso);
    const time = d.toLocaleTimeString(dateLocale, { hour: '2-digit', minute: '2-digit' });
    const today = new Date();
    const tomorrow = new Date(today.getTime() + 86_400_000);
    if (d.toDateString() === today.toDateString()) return t('home.today', { time });
    if (d.toDateString() === tomorrow.toDateString()) return t('home.tomorrow', { time });
    return `${d.toLocaleDateString(dateLocale, { day: 'numeric', month: 'short' })} ${time}`;
  };

  return (
    <View style={styles.section}>
      <View style={styles.head}>
        <View style={{ flex: 1 }}>
          <Text style={styles.title}>{t('home.upcoming')}</Text>
          <Text style={styles.hint}>{t('home.upcomingHint')}</Text>
        </View>
        <TouchableOpacity style={styles.seeAll} onPress={onSeeAll} hitSlop={8}>
          <Text style={styles.seeAllText}>{t('home.seeAll')}</Text>
          <Ionicons name="chevron-forward" size={16} color={colors.primaryLight} />
        </TouchableOpacity>
      </View>

      {matches.length === 0 ? (
        <View style={styles.empty}>
          <Ionicons name="time-outline" size={18} color={colors.textLight} />
          <Text style={styles.emptyText}>{t('home.noUpcoming')}</Text>
        </View>
      ) : (
        <ScrollView horizontal showsHorizontalScrollIndicator={false} style={styles.bleed} contentContainerStyle={styles.row}>
          {matches.map((m) => {
            const options = [
              { label: '1', option: m.mlOdds?.home },
              { label: 'X', option: m.mlOdds?.draw },
              { label: '2', option: m.mlOdds?.away },
            ];
            return (
              <TouchableOpacity key={m.id} style={styles.card} activeOpacity={0.9} onPress={() => onOpenMatch(m)}>
                <View style={styles.meta}>
                  <Text style={styles.league} numberOfLines={1}>{m.competitionName ?? ''}</Text>
                  <Text style={styles.time}>{when(m.kickoffAt)}</Text>
                </View>
                <View style={styles.team}>
                  <TeamAvatar name={m.homeTeam} logo={m.homeLogo} size={24} />
                  <Text style={styles.teamName} numberOfLines={1}>{m.homeTeam}</Text>
                </View>
                <View style={styles.team}>
                  <TeamAvatar name={m.awayTeam} logo={m.awayLogo} size={24} />
                  <Text style={styles.teamName} numberOfLines={1}>{m.awayTeam}</Text>
                </View>
                <View style={styles.odds}>
                  {options.map(({ label, option }) => (
                    <OddsButton
                      key={label}
                      label={label}
                      odds={option?.odds}
                      previousOdds={option?.previousOdds}
                      selected={!!option && selectedKeys[m.id] === option.key}
                      onPress={option ? () => onSelect(m, option) : undefined}
                    />
                  ))}
                </View>
              </TouchableOpacity>
            );
          })}
        </ScrollView>
      )}
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    section: { marginBottom: spacing.xl },
    head: { flexDirection: 'row', alignItems: 'flex-end', marginBottom: spacing.md },
    title: { fontSize: 20, fontWeight: '800', color: colors.text, letterSpacing: -0.3 },
    hint: { fontSize: 12.5, color: colors.textSecondary, marginTop: 2 },
    seeAll: { flexDirection: 'row', alignItems: 'center', gap: 2 },
    seeAllText: { color: colors.primaryLight, fontWeight: '700', fontSize: 14 },
    bleed: { marginHorizontal: -spacing.lg },
    row: { gap: spacing.md, paddingHorizontal: spacing.lg, paddingBottom: 6 },
    card: {
      width: 248, padding: spacing.md, borderRadius: 18, backgroundColor: colors.card,
      borderWidth: 1, borderColor: colors.borderLight, gap: 8,
      shadowColor: '#0D1F17', shadowOffset: { width: 0, height: 4 }, shadowOpacity: 0.05, shadowRadius: 12, elevation: 2,
    },
    meta: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', gap: 8, marginBottom: 2 },
    league: { flex: 1, fontSize: 11.5, fontWeight: '700', color: colors.textSecondary, textTransform: 'uppercase', letterSpacing: 0.3 },
    time: { fontSize: 12, fontWeight: '700', color: colors.primaryLight },
    team: { flexDirection: 'row', alignItems: 'center', gap: 8 },
    teamName: { flex: 1, fontSize: 15, fontWeight: '700', color: colors.text },
    odds: { flexDirection: 'row', gap: 6, marginTop: 4 },
    empty: {
      flexDirection: 'row', alignItems: 'center', gap: 8, padding: spacing.lg, borderRadius: 16,
      backgroundColor: colors.card, borderWidth: 1, borderColor: colors.borderLight,
    },
    emptyText: { color: colors.textSecondary, fontSize: 14 },
  });
}
