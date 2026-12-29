import { useEffect, useMemo, useState } from 'react';
import { Modal, Pressable, ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useSafeAreaInsets, SafeAreaProvider } from 'react-native-safe-area-context';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { creditService } from '../services/creditService';
import type { League } from '../types';
import { leagueDisplayName } from '../utils/leagueName';

interface Props {
  visible: boolean;
  leagues: League[];
  /** League id of the current play area; null = global league. */
  selectedLeagueId: number | null;
  /** balance: the league's credits as shown in the sheet, when known. */
  onSelect: (league: League, balance?: number) => void;
  onLocked: (league: League) => void;
  onClose: () => void;
}

/** Bottom sheet listing the user's leagues with each league's balance. */
export function PlayAreaPicker(props: Props) {
  return (
    <Modal visible={props.visible} transparent animationType="slide" statusBarTranslucent onRequestClose={props.onClose}>
      {/* A Modal is a separate native root: it needs its own provider to know the safe area. */}
      <SafeAreaProvider>
        <Sheet {...props} />
      </SafeAreaProvider>
    </Modal>
  );
}

function Sheet({ visible, leagues, selectedLeagueId, onSelect, onLocked, onClose }: Props) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const insets = useSafeAreaInsets();
  const [balances, setBalances] = useState<Record<number, number>>({});

  // fresh balances every time the sheet opens
  useEffect(() => {
    if (!visible) return;
    let cancelled = false;
    Promise.all(
      leagues.map(async (l) => {
        if (l.readOnly) return [l.id, null] as const;
        try {
          const res = l.leagueType === 'GLOBAL' ? await creditService.getGlobal() : await creditService.getLeague(l.id);
          return [l.id, res.data.credits] as const;
        } catch {
          return [l.id, null] as const;
        }
      })
    ).then((rows) => {
      if (cancelled) return;
      const next: Record<number, number> = {};
      for (const [id, credits] of rows) if (credits != null) next[id] = credits;
      setBalances(next);
    });
    return () => {
      cancelled = true;
    };
  }, [visible, leagues]);

  const typeLabel = (l: League) =>
    l.leagueType === 'GLOBAL' ? t('common.global') : l.leagueType === 'PUBLIC' ? t('common.public') : t('common.private');

  return (
    <View style={styles.root}>
      <Pressable style={styles.backdrop} onPress={onClose} accessibilityLabel={t('matches.closePicker')} />
      <View style={[styles.panel, { paddingBottom: insets.bottom + spacing.md }]}>
        <View style={styles.grabber} />
        <View style={styles.header}>
          <View style={styles.flex}>
            <Text style={styles.title}>{t('matches.choosePlayArea')}</Text>
            <Text style={styles.subtitle}>{t('matches.choosePlayAreaHint')}</Text>
          </View>
          <TouchableOpacity onPress={onClose} style={styles.closeBtn} hitSlop={8}>
            <Ionicons name="close" size={20} color={colors.text} />
          </TouchableOpacity>
        </View>
        <ScrollView style={styles.list} contentContainerStyle={styles.listContent}>
          {leagues.map((l) => {
            const selected = l.leagueType === 'GLOBAL' ? selectedLeagueId == null : selectedLeagueId === l.id;
            const locked = !!l.readOnly;
            return (
              <TouchableOpacity
                key={l.id}
                style={[styles.row, selected && styles.rowSelected]}
                activeOpacity={0.8}
                onPress={() => (locked ? onLocked(l) : onSelect(l, balances[l.id]))}
              >
                <View style={[styles.icon, selected && styles.iconSelected]}>
                  <Ionicons
                    name={locked ? 'lock-closed' : 'trophy'}
                    size={15}
                    color={selected ? colors.onHero : colors.primary}
                  />
                </View>
                <View style={styles.flex}>
                  <Text style={styles.name} numberOfLines={1}>
                    {leagueDisplayName(l.name, l.leagueType, t)}
                  </Text>
                  <Text style={styles.meta} numberOfLines={1}>
                    {locked ? t('matches.lockedLeague') : typeLabel(l)}
                  </Text>
                </View>
                {!locked && (
                  <View style={styles.balance}>
                    <Text style={styles.balanceText}>{balances[l.id] ?? '—'}</Text>
                    <Text style={styles.balanceUnit}>{t('common.credits')}</Text>
                  </View>
                )}
                {selected ? (
                  <Ionicons name="checkmark-circle" size={22} color={colors.primary} />
                ) : (
                  <Ionicons name={locked ? 'chevron-forward' : 'ellipse-outline'} size={22} color={colors.textMuted} />
                )}
              </TouchableOpacity>
            );
          })}
        </ScrollView>
      </View>
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    root: { flex: 1, justifyContent: 'flex-end' },
    backdrop: { ...StyleSheet.absoluteFill, backgroundColor: 'rgba(0,0,0,0.45)' },
    panel: {
      backgroundColor: colors.background,
      borderTopLeftRadius: radius.xl,
      borderTopRightRadius: radius.xl,
      maxHeight: '80%',
      width: '100%',
      maxWidth: 640,
      alignSelf: 'center',
    },
    grabber: {
      alignSelf: 'center',
      width: 40,
      height: 5,
      borderRadius: 3,
      backgroundColor: colors.border,
      marginTop: spacing.sm,
    },
    header: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingHorizontal: spacing.lg,
      paddingTop: spacing.md,
      paddingBottom: spacing.sm,
    },
    flex: { flex: 1 },
    title: { fontSize: 20, fontWeight: '800', color: colors.text },
    subtitle: { fontSize: 13, color: colors.textSecondary, marginTop: 2 },
    closeBtn: {
      width: 36,
      height: 36,
      borderRadius: 18,
      backgroundColor: colors.card,
      alignItems: 'center',
      justifyContent: 'center',
    },
    list: { flexGrow: 0 },
    listContent: { paddingHorizontal: spacing.lg, paddingVertical: spacing.sm, gap: spacing.sm },
    row: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.border,
      paddingHorizontal: spacing.md,
      paddingVertical: spacing.md,
    },
    rowSelected: { borderColor: colors.primary, borderWidth: 2 },
    icon: {
      width: 32,
      height: 32,
      borderRadius: 16,
      backgroundColor: colors.successBg,
      alignItems: 'center',
      justifyContent: 'center',
    },
    iconSelected: { backgroundColor: colors.hero },
    name: { fontSize: 15, fontWeight: '800', color: colors.text },
    meta: { fontSize: 12, color: colors.textSecondary, marginTop: 2 },
    balance: { flexDirection: 'row', alignItems: 'baseline', gap: 3 },
    balanceText: { fontSize: 15, fontWeight: '800', color: colors.primary },
    balanceUnit: { fontSize: 11, fontWeight: '600', color: colors.textMuted },
  });
