import { useMemo, useRef, useState, type ReactNode } from 'react';
import {
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  useWindowDimensions,
  View,
  type NativeScrollEvent,
  type NativeSyntheticEvent,
  type ScrollViewInstance,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { Button } from '../components/ui';
import { accountService } from '../services/accountService';
import { CouponDemo, LeagueDemo, PickDemo, WinDemo } from '../components/tour/TourDemos';

const RULES: { key: 1 | 2 | 3 | 4 | 5; icon: keyof typeof Ionicons.glyphMap }[] = [
  { key: 1, icon: 'ban-outline' },
  { key: 2, icon: 'wallet-outline' },
  { key: 3, icon: 'trophy-outline' },
  { key: 4, icon: 'star-outline' },
  { key: 5, icon: 'person-outline' },
];

const TOUR: { key: 1 | 2 | 3 | 4; icon: keyof typeof Ionicons.glyphMap; demo: () => ReactNode }[] = [
  { key: 1, icon: 'football-outline', demo: () => <PickDemo /> },
  { key: 2, icon: 'receipt-outline', demo: () => <CouponDemo /> },
  { key: 3, icon: 'trophy-outline', demo: () => <WinDemo /> },
  { key: 4, icon: 'people-outline', demo: () => <LeagueDemo /> },
];

/**
 * First run: four "how to play" slides, then the one-time "no real money" rules the account
 * must accept (stored on the server). `replay` (About screen) shows only the four slides.
 */
export function IntroScreen({ onAccepted, replay = false }: { onAccepted: () => void; replay?: boolean }) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const { width } = useWindowDimensions();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const scroller = useRef<ScrollViewInstance>(null);
  const [page, setPage] = useState(0);
  const [busy, setBusy] = useState(false);

  const pageCount = TOUR.length + (replay ? 0 : 1);
  const last = page === pageCount - 1;

  const goTo = (p: number) => {
    scroller.current?.scrollTo({ x: p * width, animated: true });
    setPage(p);
  };

  const onScrollEnd = (e: NativeSyntheticEvent<NativeScrollEvent>) => {
    setPage(Math.round(e.nativeEvent.contentOffset.x / Math.max(1, width)));
  };

  const finish = async () => {
    if (replay) {
      onAccepted();
      return;
    }
    setBusy(true);
    // never block the user on a network error: the screen simply comes back next launch
    await accountService.acceptDisclaimer().catch(() => undefined);
    onAccepted();
  };

  return (
    <SafeAreaView style={styles.safe}>
      <View style={styles.topBar}>
        {!last ? (
          <TouchableOpacity onPress={() => (replay ? finish() : goTo(pageCount - 1))} hitSlop={12} accessibilityRole="button">
            <Text style={styles.skip}>{replay ? t('tour.close') : t('tour.skip')}</Text>
          </TouchableOpacity>
        ) : (
          <View />
        )}
      </View>

      <ScrollView
        ref={scroller}
        horizontal
        pagingEnabled
        showsHorizontalScrollIndicator={false}
        onMomentumScrollEnd={onScrollEnd}
        style={styles.pager}
      >
        {TOUR.map(({ key, icon, demo }) => (
          <View key={key} style={[styles.page, { width }]}>
            <View style={styles.slide}>
              <View style={styles.demo}>{demo()}</View>
              <View style={styles.stepIcon}>
                <Ionicons name={icon} size={22} color={colors.onHero} />
              </View>
              <Text style={styles.slideTitle}>{t(`tour.slide${key}Title`)}</Text>
              <Text style={styles.slideText}>{t(`tour.slide${key}Text`)}</Text>
            </View>
          </View>
        ))}

        {!replay && (
          <View style={[styles.page, { width }]}>
            <ScrollView contentContainerStyle={styles.rules}>
              <View style={styles.hero}>
                <View style={styles.logo}>
                  <Ionicons name="football" size={30} color={colors.textInverse} />
                </View>
                <Text style={styles.title}>{t('intro.title')}</Text>
                <Text style={styles.subtitle}>{t('intro.subtitle')}</Text>
              </View>
              {RULES.map(({ key, icon }) => (
                <View key={key} style={styles.item}>
                  <View style={[styles.iconWrap, key === 1 && { backgroundColor: colors.danger }]}>
                    <Ionicons name={icon} size={20} color={colors.textInverse} />
                  </View>
                  <View style={styles.itemBody}>
                    <Text style={styles.itemTitle}>{t(`intro.item${key}Title`)}</Text>
                    <Text style={styles.itemText}>{t(`intro.item${key}Text`)}</Text>
                  </View>
                </View>
              ))}
            </ScrollView>
          </View>
        )}
      </ScrollView>

      <View style={styles.footer}>
        <View style={styles.dots}>
          {Array.from({ length: pageCount }, (_, i) => (
            <View key={i} style={[styles.dot, i === page && styles.dotActive]} />
          ))}
        </View>
        <Button
          title={last ? (replay ? t('tour.close') : t('intro.accept')) : t('tour.next')}
          onPress={() => (last ? finish() : goTo(page + 1))}
          loading={busy}
          size="lg"
        />
      </View>
    </SafeAreaView>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.background },
    topBar: { height: 44, paddingHorizontal: spacing.lg, alignItems: 'flex-end', justifyContent: 'center' },
    skip: { color: colors.primary, fontSize: 15, fontWeight: '700' },
    pager: { flex: 1 },
    page: { flex: 1 },
    slide: {
      flex: 1, paddingHorizontal: spacing.xl, justifyContent: 'center', alignItems: 'center',
      width: '100%', maxWidth: 520, alignSelf: 'center',
    },
    demo: { width: '100%', marginBottom: spacing.xxl },
    stepIcon: {
      width: 44, height: 44, borderRadius: 22, backgroundColor: colors.primary,
      alignItems: 'center', justifyContent: 'center', marginBottom: spacing.md,
    },
    slideTitle: { fontSize: 26, fontWeight: '800', color: colors.text, textAlign: 'center', marginBottom: spacing.sm },
    slideText: { fontSize: 16, lineHeight: 23, color: colors.textSecondary, textAlign: 'center' },
    rules: { padding: spacing.lg, gap: spacing.md, width: '100%', maxWidth: 560, alignSelf: 'center' },
    hero: { alignItems: 'center', paddingBottom: spacing.sm },
    logo: {
      width: 60, height: 60, borderRadius: 30, backgroundColor: colors.primary,
      alignItems: 'center', justifyContent: 'center', marginBottom: spacing.md,
    },
    title: { fontSize: 26, fontWeight: '800', color: colors.text },
    subtitle: { fontSize: 15, color: colors.textSecondary, marginTop: spacing.xs },
    item: {
      flexDirection: 'row', gap: spacing.md, padding: spacing.md, borderRadius: radius.lg,
      backgroundColor: colors.card, borderWidth: 1, borderColor: colors.borderLight,
    },
    iconWrap: {
      width: 38, height: 38, borderRadius: 19, backgroundColor: colors.primary,
      alignItems: 'center', justifyContent: 'center',
    },
    itemBody: { flex: 1 },
    itemTitle: { fontSize: 16, fontWeight: '700', color: colors.text, marginBottom: 2 },
    itemText: { fontSize: 14, color: colors.textSecondary, lineHeight: 20 },
    footer: {
      paddingHorizontal: spacing.lg, paddingTop: spacing.md, paddingBottom: spacing.lg, gap: spacing.md,
      width: '100%', maxWidth: 560, alignSelf: 'center',
    },
    dots: { flexDirection: 'row', justifyContent: 'center', gap: 6 },
    dot: { width: 7, height: 7, borderRadius: 4, backgroundColor: colors.border },
    dotActive: { width: 22, backgroundColor: colors.primary },
  });
}
