import { useMemo } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Ionicons from '@expo/vector-icons/Ionicons';
import { spacing, useTheme } from '../../theme';

type IconName = keyof typeof Ionicons.glyphMap;

/**
 * Dark green header of the auth screens with faint pitch markings (no image assets needed).
 * `compact` is used by register / password reset, which need more room for the form.
 */
export function AuthHero({
  title,
  subtitle,
  icon = 'football',
  chips,
  compact,
  onBack,
  backLabel,
}: {
  title: string;
  subtitle?: string;
  icon?: IconName;
  chips?: { icon: IconName; label: string }[];
  compact?: boolean;
  onBack?: () => void;
  backLabel?: string;
}) {
  const { colors } = useTheme();
  const insets = useSafeAreaInsets();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const logo = compact ? 60 : 80;

  return (
    <View style={[styles.hero, { paddingTop: insets.top + (compact ? spacing.lg : spacing.xxl) }, compact && styles.heroCompact]}>
      {/* pitch markings */}
      <View pointerEvents="none" style={StyleSheet.absoluteFill}>
        <View style={styles.glow} />
        <View style={styles.box} />
        <View style={styles.halfway} />
        <View style={styles.centerCircle} />
        <View style={styles.centerSpot} />
      </View>

      {onBack && (
        <TouchableOpacity style={[styles.back, { top: insets.top + spacing.sm }]} onPress={onBack} hitSlop={12}>
          <Ionicons name="chevron-back" size={20} color={colors.onHero} />
          {backLabel ? <Text style={styles.backText}>{backLabel}</Text> : null}
        </TouchableOpacity>
      )}

      <View style={[styles.logo, { width: logo, height: logo, borderRadius: logo / 2 }]}>
        <Ionicons name={icon} size={logo * 0.48} color={colors.hero} />
      </View>
      <Text style={[styles.title, compact && styles.titleCompact]}>{title}</Text>
      {subtitle ? <Text style={styles.subtitle}>{subtitle}</Text> : null}

      {chips && chips.length > 0 && (
        <View style={styles.chips}>
          {chips.map((c) => (
            <View key={c.label} style={styles.chip}>
              <Ionicons name={c.icon} size={13} color={colors.selection} />
              <Text style={styles.chipText}>{c.label}</Text>
            </View>
          ))}
        </View>
      )}
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  const line = 'rgba(255,255,255,0.09)';
  return StyleSheet.create({
    hero: {
      backgroundColor: colors.hero,
      paddingHorizontal: spacing.xl,
      paddingBottom: spacing.xxxl * 2,
      borderBottomLeftRadius: 32,
      borderBottomRightRadius: 32,
      alignItems: 'center',
      overflow: 'hidden',
    },
    heroCompact: { paddingBottom: spacing.xxxl * 2 },
    glow: {
      position: 'absolute', width: 340, height: 340, borderRadius: 170,
      backgroundColor: colors.heroSoft, opacity: 0.35, top: -170, right: -120,
    },
    box: {
      position: 'absolute', top: -2, alignSelf: 'center', left: '22%', right: '22%', height: 86,
      borderWidth: 1.5, borderTopWidth: 0, borderColor: line, borderBottomLeftRadius: 4, borderBottomRightRadius: 4,
    },
    halfway: { position: 'absolute', left: 0, right: 0, bottom: 64, height: 1.5, backgroundColor: line },
    centerCircle: {
      position: 'absolute', width: 150, height: 150, borderRadius: 75, borderWidth: 1.5, borderColor: line,
      bottom: 64 - 75, alignSelf: 'center', left: '50%', marginLeft: -75,
    },
    centerSpot: {
      position: 'absolute', width: 8, height: 8, borderRadius: 4, backgroundColor: line,
      bottom: 64 - 4, left: '50%', marginLeft: -4,
    },
    back: { position: 'absolute', left: spacing.md, flexDirection: 'row', alignItems: 'center', gap: 2, zIndex: 2 },
    backText: { color: colors.onHero, fontSize: 15, fontWeight: '600' },
    logo: {
      backgroundColor: colors.selection,
      alignItems: 'center',
      justifyContent: 'center',
      borderWidth: 4,
      borderColor: 'rgba(255,255,255,0.18)',
      marginBottom: spacing.md,
    },
    title: { fontSize: 30, fontWeight: '800', color: colors.onHero, letterSpacing: -0.6, textAlign: 'center' },
    titleCompact: { fontSize: 24 },
    subtitle: { fontSize: 15, color: colors.onHeroMuted, marginTop: 6, textAlign: 'center', lineHeight: 21 },
    chips: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'center', gap: 8, marginTop: spacing.lg },
    chip: {
      flexDirection: 'row', alignItems: 'center', gap: 5, paddingHorizontal: 11, paddingVertical: 6,
      borderRadius: 999, backgroundColor: 'rgba(255,255,255,0.12)',
    },
    chipText: { color: colors.onHero, fontSize: 12.5, fontWeight: '700' },
  });
}
