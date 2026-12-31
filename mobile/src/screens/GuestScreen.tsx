import { useMemo } from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useNavigation } from '@react-navigation/native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { Button } from '../components/ui';
import { GoogleButton, googleSignInAvailable } from '../components/auth/GoogleButton';
import { useGuest } from '../auth/GuestContext';
import type { GooglePendingSignup } from '../auth/googleAuth';
import { useTranslation } from '../i18n';
import { spacing, useTheme } from '../theme';

export type GuestVariant = 'home' | 'coupons' | 'leagues' | 'profile';

const ICONS: Record<GuestVariant, keyof typeof Ionicons.glyphMap> = {
  home: 'football', coupons: 'receipt', leagues: 'trophy', profile: 'person',
};

const FEATURES: { icon: keyof typeof Ionicons.glyphMap; key: string }[] = [
  { icon: 'football-outline', key: 'predict' },
  { icon: 'trophy-outline', key: 'leagues' },
  { icon: 'people-outline', key: 'friends' },
  { icon: 'shield-checkmark-outline', key: 'free' },
];

/** What a guest sees on the home, coupons, leagues and profile tabs: what it is, and how to join. */
export function GuestScreen({
  variant,
  onSignedIn,
  onGooglePending,
}: {
  variant: GuestVariant;
  onSignedIn: () => void;
  onGooglePending: (pending: GooglePendingSignup) => void;
}) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const insets = useSafeAreaInsets();
  const navigation = useNavigation();
  const { openAuth } = useGuest();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const home = variant === 'home';

  return (
    <ScrollView
      style={styles.root}
      contentContainerStyle={[styles.content, home && { paddingTop: insets.top + spacing.xl }]}
    >
      <View style={styles.inner}>
        <View style={styles.icon}>
          <Ionicons name={ICONS[variant]} size={34} color={colors.primary} />
        </View>
        <Text style={styles.title}>{t(`guest.${variant}.title`)}</Text>
        <Text style={styles.text}>{t(`guest.${variant}.text`)}</Text>

        {home && (
          <View style={styles.features}>
            {FEATURES.map((f) => (
              <View key={f.key} style={styles.feature}>
                <Ionicons name={f.icon} size={22} color={colors.primary} />
                <View style={{ flex: 1 }}>
                  <Text style={styles.featureTitle}>{t(`guest.features.${f.key}Title`)}</Text>
                  <Text style={styles.featureText}>{t(`guest.features.${f.key}Text`)}</Text>
                </View>
              </View>
            ))}
          </View>
        )}

        <View style={styles.actions}>
          <GoogleButton onSignedIn={onSignedIn} onNeedsProfile={onGooglePending} />
          <Button
            title={t('guest.registerEmail')}
            onPress={() => openAuth('register')}
            variant={googleSignInAvailable ? 'outline' : 'primary'}
            size="lg"
          />
          {home && (
            <Button
              title={t('guest.browseMatches')}
              onPress={() => navigation.navigate('Matches' as never)}
              variant="secondary"
              size="lg"
            />
          )}
          <TouchableOpacity onPress={() => openAuth('login')} hitSlop={8} style={styles.loginRow}>
            <Text style={styles.muted}>{t('auth.haveAccount')} </Text>
            <Text style={styles.link}>{t('auth.signIn')}</Text>
          </TouchableOpacity>
        </View>
      </View>
    </ScrollView>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    root: { flex: 1, backgroundColor: colors.background },
    content: { flexGrow: 1, justifyContent: 'center', padding: spacing.xl, paddingBottom: 120 },
    inner: { width: '100%', maxWidth: 480, alignSelf: 'center', alignItems: 'center' },
    icon: {
      width: 72, height: 72, borderRadius: 36, backgroundColor: colors.primaryMuted,
      alignItems: 'center', justifyContent: 'center', marginBottom: spacing.lg,
    },
    title: { fontSize: 24, fontWeight: '800', color: colors.text, textAlign: 'center', marginBottom: spacing.sm },
    text: { fontSize: 15, lineHeight: 22, color: colors.textSecondary, textAlign: 'center' },
    features: {
      width: '100%', marginTop: spacing.xl, padding: spacing.lg, gap: spacing.lg, borderRadius: 20,
      backgroundColor: colors.card, borderWidth: 1, borderColor: colors.borderLight,
    },
    feature: { flexDirection: 'row', gap: spacing.md, alignItems: 'flex-start' },
    featureTitle: { fontSize: 15, fontWeight: '700', color: colors.text },
    featureText: { fontSize: 13, lineHeight: 19, color: colors.textSecondary, marginTop: 2 },
    actions: { width: '100%', gap: spacing.md, marginTop: spacing.xl },
    loginRow: { flexDirection: 'row', justifyContent: 'center', paddingVertical: spacing.xs },
    muted: { color: colors.textSecondary, fontSize: 14 },
    link: { color: colors.primary, fontSize: 14, fontWeight: '700' },
  });
}
