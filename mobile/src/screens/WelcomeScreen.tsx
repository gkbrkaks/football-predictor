import { useMemo, useRef, useState } from 'react';
import {
  ScrollView, StyleSheet, Text, TouchableOpacity, View, useWindowDimensions, type ScrollViewInstance,
  type NativeScrollEvent, type NativeSyntheticEvent,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Ionicons from '@expo/vector-icons/Ionicons';
import { Button } from '../components/ui';
import { GoogleButton, googleSignInAvailable } from '../components/auth/GoogleButton';
import type { GooglePendingSignup } from '../auth/googleAuth';
import { useTranslation } from '../i18n';
import { spacing, useTheme } from '../theme';

const SLIDES: { icon: keyof typeof Ionicons.glyphMap; key: string }[] = [
  { icon: 'football', key: 'predict' },
  { icon: 'trophy', key: 'leagues' },
  { icon: 'shield-checkmark', key: 'free' },
];

/** First launch: what the game is (three swipeable cards), then Google / e-mail / just look around. */
export function WelcomeScreen({
  onBrowse,
  onRegister,
  onLogin,
  onSignedIn,
  onGooglePending,
}: {
  onBrowse: () => void;
  onRegister: () => void;
  onLogin: () => void;
  onSignedIn: () => void;
  onGooglePending: (pending: GooglePendingSignup) => void;
}) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const insets = useSafeAreaInsets();
  const { width: windowWidth } = useWindowDimensions();
  const width = Math.min(windowWidth, 560);
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [page, setPage] = useState(0);
  const scroller = useRef<ScrollViewInstance>(null);

  const onScroll = (e: NativeSyntheticEvent<NativeScrollEvent>) => {
    const p = Math.round(e.nativeEvent.contentOffset.x / width);
    if (p !== page) setPage(p);
  };

  return (
    <View style={[styles.root, { paddingTop: insets.top + spacing.lg }]}>
      <View style={styles.inner}>
        <View style={styles.brandRow}>
          <Text style={styles.brand}>NinetyDuel</Text>
          <TouchableOpacity onPress={onBrowse} hitSlop={10}>
            <Text style={styles.skip}>{t('guest.welcome.skip')}</Text>
          </TouchableOpacity>
        </View>

        <ScrollView
          ref={scroller}
          horizontal
          pagingEnabled
          showsHorizontalScrollIndicator={false}
          onScroll={onScroll}
          scrollEventThrottle={16}
          style={{ width, flexGrow: 0 }}
        >
          {SLIDES.map((s) => (
            <View key={s.key} style={[styles.slide, { width }]}>
              <View style={styles.iconCircle}>
                <Ionicons name={s.icon} size={44} color={colors.hero} />
              </View>
              <Text style={styles.title}>{t(`guest.welcome.${s.key}Title`)}</Text>
              <Text style={styles.text}>{t(`guest.welcome.${s.key}Text`)}</Text>
            </View>
          ))}
        </ScrollView>

        <View style={styles.dots}>
          {SLIDES.map((s, i) => (
            <TouchableOpacity
              key={s.key}
              onPress={() => scroller.current?.scrollTo({ x: i * width, animated: true })}
              hitSlop={6}
              accessibilityLabel={`${i + 1}/${SLIDES.length}`}
            >
              <View style={[styles.dot, i === page && styles.dotActive]} />
            </TouchableOpacity>
          ))}
        </View>
      </View>

      <View style={[styles.card, { paddingBottom: insets.bottom + spacing.xl }]}>
        <View style={styles.actions}>
          <GoogleButton onSignedIn={onSignedIn} onNeedsProfile={onGooglePending} />
          <Button
            title={t('guest.registerEmail')}
            onPress={onRegister}
            variant={googleSignInAvailable ? 'outline' : 'primary'}
            size="lg"
          />
          <Button title={t('guest.browse')} onPress={onBrowse} variant="ghost" size="md" />
          <TouchableOpacity onPress={onLogin} hitSlop={8} style={styles.loginRow}>
            <Text style={styles.muted}>{t('auth.haveAccount')} </Text>
            <Text style={styles.link}>{t('auth.signIn')}</Text>
          </TouchableOpacity>
        </View>
      </View>
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    root: { flex: 1, backgroundColor: colors.hero },
    inner: { flex: 1, alignItems: 'center', justifyContent: 'center', width: '100%', maxWidth: 560, alignSelf: 'center' },
    brandRow: {
      position: 'absolute', top: 0, left: 0, right: 0, flexDirection: 'row', justifyContent: 'space-between',
      alignItems: 'center', paddingHorizontal: spacing.xl,
    },
    brand: { color: colors.onHero, fontSize: 20, fontWeight: '800' },
    skip: { color: colors.onHero, opacity: 0.8, fontSize: 15, fontWeight: '600' },
    slide: { alignItems: 'center', paddingHorizontal: spacing.xxxl },
    iconCircle: {
      width: 96, height: 96, borderRadius: 48, backgroundColor: colors.selection,
      alignItems: 'center', justifyContent: 'center', marginBottom: spacing.xl,
    },
    title: { color: colors.onHero, fontSize: 26, fontWeight: '800', textAlign: 'center', marginBottom: spacing.md },
    text: { color: colors.onHero, opacity: 0.85, fontSize: 16, lineHeight: 23, textAlign: 'center' },
    dots: { flexDirection: 'row', gap: 8, marginTop: spacing.xl },
    dot: { width: 8, height: 8, borderRadius: 4, backgroundColor: 'rgba(255,255,255,0.35)' },
    dotActive: { width: 22, backgroundColor: colors.selection },
    card: {
      backgroundColor: colors.card, borderTopLeftRadius: 28, borderTopRightRadius: 28,
      paddingHorizontal: spacing.xl, paddingTop: spacing.xl,
    },
    actions: { width: '100%', maxWidth: 480, alignSelf: 'center', gap: spacing.md },
    loginRow: { flexDirection: 'row', justifyContent: 'center', paddingVertical: spacing.xs },
    muted: { color: colors.textSecondary, fontSize: 14 },
    link: { color: colors.primary, fontSize: 14, fontWeight: '700' },
  });
}
