import { useMemo } from 'react';
import { Linking, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { usePremium } from '../premium/PremiumContext';
import type { PremiumLimit } from '../types';

/** Membership status for the settings screen. */
export function MembershipCard({ onOpenPremium }: { onOpenPremium: () => void }) {
  const { t, dateLocale } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const { status } = usePremium();

  const premium = !!status?.premium;
  const store = status?.platform === 'GOOGLE' ? t('premium.googlePlay') : t('premium.appStore');
  const expiry = status?.expiresAt
    ? new Date(status.expiresAt).toLocaleDateString(dateLocale, { day: 'numeric', month: 'long', year: 'numeric' })
    : null;

  const limitText = (l?: PremiumLimit) => {
    if (!l) return '—';
    const base = l.limit == null ? `${l.used} · ${t('premium.unlimited')}` : `${l.used} / ${l.limit}`;
    return l.readOnly ? `${base} · ${t('premium.readOnlyCount', { count: l.readOnly })}` : base;
  };
  const nextChange = [status?.privateLeagues, status?.publicLeagues]
    .map((l) => l?.activeChangeAvailableAt)
    .filter((d): d is string => !!d)
    .sort()[0];

  return (
    <View style={styles.card}>
      <View style={styles.header}>
        <Text style={styles.title}>{t('premium.membership')}</Text>
        <View style={[styles.badge, premium ? styles.badgePremium : styles.badgeFree]}>
          {premium && <Ionicons name="diamond" size={12} color={colors.onSelection} />}
          <Text style={[styles.badgeText, premium && styles.badgeTextPremium]}>
            {premium ? t('premium.title') : t('premium.free')}
          </Text>
        </View>
      </View>

      {premium && (
        <View style={styles.details}>
          <Text style={styles.detail}>
            {status?.plan === 'YEARLY' ? t('premium.yearly') : t('premium.monthly')} · {store}
          </Text>
          {status?.inTrial && status.expiresAt ? (
            <>
              <Text style={styles.trial}>
                {t('premium.trialActive', {
                  days: Math.max(0, Math.ceil((new Date(status.expiresAt).getTime() - Date.now()) / 86_400_000)),
                })}
              </Text>
              {expiry && <Text style={styles.detailMuted}>{t('premium.trialEndsOn', { date: expiry })}</Text>}
            </>
          ) : (
            expiry && (
              <Text style={styles.detailMuted}>
                {status?.autoRenew ? t('premium.renewsOn', { date: expiry }) : t('premium.expiresOn', { date: expiry })}
              </Text>
            )
          )}
          {!status?.autoRenew && <Text style={styles.detailMuted}>{t('premium.autoRenewOff')}</Text>}
        </View>
      )}

      {status?.billingIssue && (
        <View style={styles.warning}>
          <Ionicons name="alert-circle" size={16} color={colors.danger} />
          <Text style={styles.warningText}>{t('premium.billingIssue', { store })}</Text>
        </View>
      )}

      <View style={styles.limits}>
        <Text style={styles.limitsTitle}>{t('premium.limitsTitle')}</Text>
        <View style={styles.limitRow}>
          <Text style={styles.limitLabel}>{t('premium.privateLeagues')}</Text>
          <Text style={styles.limitValue}>{limitText(status?.privateLeagues)}</Text>
        </View>
        <View style={styles.limitRow}>
          <Text style={styles.limitLabel}>{t('premium.publicLeagues')}</Text>
          <Text style={styles.limitValue}>{limitText(status?.publicLeagues)}</Text>
        </View>
        {!!nextChange && (
          <Text style={styles.detailMuted}>
            {t('premium.nextChange', {
              date: new Date(nextChange).toLocaleDateString(dateLocale, { day: 'numeric', month: 'long' }),
            })}
          </Text>
        )}
      </View>

      {premium && status?.manageUrl ? (
        <TouchableOpacity style={styles.secondaryBtn} onPress={() => Linking.openURL(status.manageUrl!)}>
          <Text style={styles.secondaryText}>{t('premium.manage')}</Text>
        </TouchableOpacity>
      ) : (
        <TouchableOpacity style={styles.primaryBtn} onPress={onOpenPremium} activeOpacity={0.85}>
          <Ionicons name="diamond" size={16} color={colors.onSelection} />
          <Text style={styles.primaryText}>{t('premium.subscribe')}</Text>
        </TouchableOpacity>
      )}
      <TouchableOpacity onPress={onOpenPremium} style={styles.link}>
        <Text style={styles.linkText}>{premium ? t('premium.title') : t('premium.restore')}</Text>
      </TouchableOpacity>
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: {
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
      padding: spacing.lg,
      gap: spacing.md,
    },
    header: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
    title: { fontSize: 17, fontWeight: '700', color: colors.text },
    badge: { flexDirection: 'row', alignItems: 'center', gap: 4, borderRadius: radius.full, paddingHorizontal: 10, paddingVertical: 4 },
    badgeFree: { backgroundColor: colors.background },
    badgePremium: { backgroundColor: colors.selection },
    badgeText: { fontSize: 12, fontWeight: '800', color: colors.textSecondary },
    badgeTextPremium: { color: colors.onSelection },
    details: { gap: 2 },
    detail: { fontSize: 15, fontWeight: '700', color: colors.text },
    detailMuted: { fontSize: 13, color: colors.textMuted },
    trial: { fontSize: 13, fontWeight: '800', color: colors.success },
    warning: { flexDirection: 'row', gap: spacing.sm, backgroundColor: colors.dangerSoft, borderRadius: radius.md, padding: spacing.sm },
    warningText: { flex: 1, fontSize: 12, color: colors.text, lineHeight: 17 },
    limits: { backgroundColor: colors.background, borderRadius: radius.md, padding: spacing.md, gap: 6 },
    limitsTitle: { fontSize: 12, fontWeight: '800', color: colors.textMuted, textTransform: 'uppercase', letterSpacing: 0.4 },
    limitRow: { flexDirection: 'row', justifyContent: 'space-between' },
    limitLabel: { fontSize: 14, color: colors.text, fontWeight: '600' },
    limitValue: { fontSize: 14, color: colors.text, fontWeight: '800' },
    primaryBtn: {
      flexDirection: 'row',
      gap: spacing.sm,
      backgroundColor: colors.selection,
      borderRadius: radius.md,
      paddingVertical: 13,
      alignItems: 'center',
      justifyContent: 'center',
    },
    primaryText: { color: colors.onSelection, fontWeight: '800', fontSize: 15 },
    secondaryBtn: { borderRadius: radius.md, borderWidth: 1, borderColor: colors.border, paddingVertical: 12, alignItems: 'center' },
    secondaryText: { color: colors.primary, fontWeight: '700' },
    link: { alignItems: 'center' },
    linkText: { color: colors.primary, fontWeight: '700', fontSize: 13 },
  });
}
