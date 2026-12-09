import { useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  Linking,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { usePremium } from '../premium/PremiumContext';
import { PRIVACY_URL, TERMS_URL } from '../config';

/** Paywall + subscription management. */
export function PremiumScreen() {
  const { t, dateLocale } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const { status, plans, storeAvailable, purchasing, error, loadPlans, purchase, restore, refresh } = usePremium();
  const [selected, setSelected] = useState<string | null>(null);
  const [restoring, setRestoring] = useState(false);
  const wasPremium = useState(() => status?.premium ?? false)[0];

  const isWeb = Platform.OS === 'web';
  const store =
    Platform.OS === 'ios' ? t('premium.appStore') : Platform.OS === 'android' ? t('premium.googlePlay') : t('premium.appStores');

  useEffect(() => {
    refresh();
    loadPlans();
  }, [refresh, loadPlans]);

  useEffect(() => {
    // preselect the yearly plan (best value)
    if (!selected && plans.length > 0) {
      setSelected((plans.find((p) => p.period === 'YEARLY') ?? plans[0]).productId);
    }
  }, [plans, selected]);

  useEffect(() => {
    if (!wasPremium && status?.premium) Alert.alert(t('premium.title'), t('premium.welcome'));
  }, [status?.premium, wasPremium, t]);

  const onRestore = async () => {
    setRestoring(true);
    const count = await restore();
    setRestoring(false);
    Alert.alert(t('premium.title'), count > 0 ? t('premium.restored', { count }) : t('premium.nothingToRestore'));
  };

  const benefits: { icon: keyof typeof Ionicons.glyphMap; text: string }[] = [
    { icon: 'lock-closed', text: t('premium.benefitPrivate') },
    { icon: 'people', text: t('premium.benefitPublic') },
    { icon: 'star', text: t('premium.benefitBadge') },
    { icon: 'git-compare', text: t('premium.benefitH2h') },
    { icon: 'receipt', text: t('premium.benefitFriendCoupons') },
    { icon: 'stats-chart', text: t('premium.benefitMyStats') },
    { icon: 'phone-portrait', text: t('premium.benefitDevices') },
    { icon: 'shield-checkmark', text: t('premium.benefitNoMoney') },
  ];

  const isPremium = !!status?.premium;
  // Android only lists offers the user is eligible for; on iOS we also check our own history.
  const showsTrial = (plan?: { trialDays?: number }) =>
    !!plan?.trialDays && (Platform.OS === 'android' || status?.trialEligible !== false);
  const selectedPlan = plans.find((p) => p.productId === selected);
  const selectedTrial = showsTrial(selectedPlan) ? selectedPlan : undefined;
  const per = (period?: string) => (period === 'YEARLY' ? t('premium.perYear') : t('premium.perMonth'));
  const expiry = status?.expiresAt
    ? new Date(status.expiresAt).toLocaleDateString(dateLocale, { day: 'numeric', month: 'long', year: 'numeric' })
    : null;

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <View style={styles.hero}>
        <View style={styles.crown}>
          <Ionicons name="diamond" size={30} color={colors.onSelection} />
        </View>
        <Text style={styles.heroTitle}>{t('premium.heroTitle')}</Text>
        <Text style={styles.heroSubtitle}>{t('premium.heroSubtitle')}</Text>
      </View>

      <View style={styles.card}>
        {benefits.map((b) => (
          <View key={b.text} style={styles.benefit}>
            <View style={styles.benefitIcon}>
              <Ionicons name={b.icon} size={16} color={colors.primary} />
            </View>
            <Text style={styles.benefitText}>{b.text}</Text>
          </View>
        ))}
      </View>

      {isPremium ? (
        <View style={[styles.card, styles.activeCard]}>
          <View style={styles.activeRow}>
            <Ionicons name="checkmark-circle" size={22} color={colors.success} />
            <Text style={styles.activeTitle}>{t('premium.active')}</Text>
          </View>
          {status?.inTrial && status.expiresAt && (
            <Text style={styles.activeText}>
              {t('premium.trialActive', {
                days: Math.max(0, Math.ceil((new Date(status.expiresAt).getTime() - Date.now()) / 86_400_000)),
              })}
            </Text>
          )}
          <Text style={styles.activeText}>
            {status?.plan === 'YEARLY' ? t('premium.yearly') : t('premium.monthly')}
            {expiry ? ` · ${status?.autoRenew ? t('premium.renewsOn', { date: expiry }) : t('premium.expiresOn', { date: expiry })}` : ''}
          </Text>
          {status?.manageUrl && (
            <TouchableOpacity style={styles.secondaryBtn} onPress={() => Linking.openURL(status.manageUrl!)}>
              <Text style={styles.secondaryText}>{t('premium.manage')}</Text>
            </TouchableOpacity>
          )}
        </View>
      ) : !storeAvailable ? (
        <View style={styles.notice}>
          <Ionicons name="information-circle" size={18} color={colors.warning} />
          <Text style={styles.noticeText}>{t(isWeb ? 'premium.webNotice' : 'premium.storeUnavailable')}</Text>
        </View>
      ) : plans.length === 0 ? (
        <View style={styles.loadingBox}>
          <ActivityIndicator color={colors.primary} />
          <Text style={styles.loadingText}>{t('premium.loadingPlans')}</Text>
        </View>
      ) : (
        <View style={styles.plans}>
          {plans.map((plan) => {
            const active = selected === plan.productId;
            const yearly = plan.period === 'YEARLY';
            return (
              <TouchableOpacity
                key={plan.productId}
                style={[styles.plan, active && styles.planActive]}
                onPress={() => setSelected(plan.productId)}
                activeOpacity={0.85}
              >
                {(yearly || showsTrial(plan)) && (
                  <View style={styles.badge}>
                    <Text style={styles.badgeText}>
                      {showsTrial(plan) ? t('premium.trialBadge', { days: plan.trialDays! }) : t('premium.bestValue')}
                    </Text>
                  </View>
                )}
                <View style={[styles.radio, active && styles.radioActive]}>
                  {active && <View style={styles.radioDot} />}
                </View>
                <View style={styles.flex}>
                  <Text style={styles.planName}>{yearly ? t('premium.yearly') : t('premium.monthly')}</Text>
                  {showsTrial(plan) && (
                    <Text style={styles.planSub}>
                      {t('premium.trialBadge', { days: plan.trialDays! })} ·{' '}
                      {t('premium.thenPrice', { price: plan.price, per: per(plan.period) })}
                    </Text>
                  )}
                </View>
                <Text style={styles.planPrice}>
                  {plan.price}
                  <Text style={styles.planPer}> {yearly ? t('premium.perYear') : t('premium.perMonth')}</Text>
                </Text>
              </TouchableOpacity>
            );
          })}
        </View>
      )}

      {!!error && <Text style={styles.error}>{error}</Text>}

      {!isPremium && storeAvailable && plans.length > 0 && (
        <TouchableOpacity
          style={[styles.primaryBtn, (purchasing || !selected) && styles.dim]}
          disabled={purchasing || !selected}
          onPress={() => selected && purchase(selected)}
          activeOpacity={0.85}
        >
          {purchasing ? (
            <ActivityIndicator color={colors.onSelection} />
          ) : (
            <Text style={styles.primaryText}>
              {selectedTrial ? t('premium.startTrial', { days: selectedTrial.trialDays! }) : t('premium.subscribe')}
            </Text>
          )}
        </TouchableOpacity>
      )}

      {storeAvailable && (
        <TouchableOpacity style={styles.linkBtn} onPress={onRestore} disabled={restoring}>
          {restoring ? (
            <ActivityIndicator color={colors.primary} size="small" />
          ) : (
            <Text style={styles.linkText}>{t('premium.restore')}</Text>
          )}
        </TouchableOpacity>
      )}

      {selectedTrial && !isPremium && (
        <Text style={styles.legal}>
          {t('premium.trialLegal', {
            days: selectedTrial.trialDays!,
            price: selectedTrial.price,
            per: per(selectedTrial.period),
          })}
        </Text>
      )}
      <Text style={styles.legal}>{t('premium.legal', { store })}</Text>
      <View style={styles.legalLinks}>
        <Text style={styles.legalLink} onPress={() => Linking.openURL(TERMS_URL)}>
          {t('premium.terms')}
        </Text>
        <Text style={styles.legalDot}>·</Text>
        <Text style={styles.legalLink} onPress={() => Linking.openURL(PRIVACY_URL)}>
          {t('premium.privacy')}
        </Text>
      </View>
    </ScrollView>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    flex: { flex: 1 },
    dim: { opacity: 0.5 },
    container: { flex: 1, backgroundColor: colors.background },
    content: { width: '100%', maxWidth: 560, alignSelf: 'center', padding: spacing.lg, gap: spacing.md, paddingBottom: spacing.xxxl },
    hero: {
      backgroundColor: colors.hero,
      borderRadius: radius.xl,
      padding: spacing.xl,
      alignItems: 'center',
      gap: spacing.sm,
    },
    crown: {
      width: 64,
      height: 64,
      borderRadius: 32,
      backgroundColor: colors.selection,
      alignItems: 'center',
      justifyContent: 'center',
      marginBottom: spacing.xs,
    },
    heroTitle: { color: colors.onHero, fontSize: 22, fontWeight: '800', textAlign: 'center' },
    heroSubtitle: { color: colors.onHeroMuted, fontSize: 14, textAlign: 'center', lineHeight: 20 },
    card: {
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
      padding: spacing.lg,
      gap: spacing.md,
    },
    benefit: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    benefitIcon: {
      width: 30,
      height: 30,
      borderRadius: 15,
      backgroundColor: colors.primaryMuted,
      alignItems: 'center',
      justifyContent: 'center',
    },
    benefitText: { flex: 1, fontSize: 14, fontWeight: '600', color: colors.text },
    plans: { gap: spacing.sm },
    plan: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 2,
      borderColor: colors.borderLight,
      padding: spacing.lg,
    },
    planActive: { borderColor: colors.primary, backgroundColor: colors.primaryMuted },
    badge: {
      position: 'absolute',
      top: -10,
      right: spacing.lg,
      backgroundColor: colors.selection,
      borderRadius: radius.full,
      paddingHorizontal: 10,
      paddingVertical: 3,
    },
    badgeText: { fontSize: 11, fontWeight: '800', color: colors.onSelection },
    radio: {
      width: 22,
      height: 22,
      borderRadius: 11,
      borderWidth: 2,
      borderColor: colors.border,
      alignItems: 'center',
      justifyContent: 'center',
    },
    radioActive: { borderColor: colors.primary },
    radioDot: { width: 10, height: 10, borderRadius: 5, backgroundColor: colors.primary },
    planName: { fontSize: 16, fontWeight: '800', color: colors.text },
    planPrice: { fontSize: 17, fontWeight: '800', color: colors.text },
    planSub: { fontSize: 12, fontWeight: '600', color: colors.success, marginTop: 2 },
    planPer: { fontSize: 12, fontWeight: '600', color: colors.textMuted },
    primaryBtn: {
      backgroundColor: colors.selection,
      borderRadius: radius.lg,
      paddingVertical: spacing.lg,
      alignItems: 'center',
    },
    primaryText: { color: colors.onSelection, fontSize: 16, fontWeight: '800' },
    secondaryBtn: {
      borderRadius: radius.md,
      borderWidth: 1,
      borderColor: colors.border,
      paddingVertical: 12,
      alignItems: 'center',
    },
    secondaryText: { color: colors.primary, fontWeight: '700' },
    linkBtn: { alignItems: 'center', paddingVertical: spacing.sm },
    linkText: { color: colors.primary, fontWeight: '700', fontSize: 14 },
    activeCard: { borderColor: colors.success },
    activeRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    activeTitle: { fontSize: 17, fontWeight: '800', color: colors.text },
    activeText: { fontSize: 14, color: colors.textSecondary, fontWeight: '600' },
    notice: {
      flexDirection: 'row',
      gap: spacing.sm,
      backgroundColor: colors.warningBg,
      borderRadius: radius.md,
      padding: spacing.md,
    },
    noticeText: { flex: 1, color: colors.text, fontSize: 13, lineHeight: 18 },
    loadingBox: { alignItems: 'center', gap: spacing.sm, paddingVertical: spacing.lg },
    loadingText: { color: colors.textMuted },
    error: { color: colors.danger, textAlign: 'center', fontSize: 13 },
    legal: { fontSize: 11, color: colors.textMuted, textAlign: 'center', lineHeight: 16 },
    legalLinks: { flexDirection: 'row', justifyContent: 'center', gap: spacing.sm },
    legalLink: { fontSize: 12, color: colors.primary, fontWeight: '700' },
    legalDot: { fontSize: 12, color: colors.textMuted },
  });
}
