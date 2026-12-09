import { useMemo } from 'react';
import { Linking, ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { spacing, useTheme } from '../theme';
import { Card } from '../components/ui';
import { PRIVACY_URL, TERMS_URL } from '../config';
import appJson from '../../app.json';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { RootStackParamList } from '../navigation/types';

type Section = { icon: keyof typeof Ionicons.glyphMap; title: string; text: string; highlight?: boolean };

/** Game rules + the permanent "no real money" statement (also reviewed by Apple / Google). */
export function AboutScreen() {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const navigation = useNavigation<NativeStackNavigationProp<RootStackParamList>>();

  const sections: Section[] = [
    { icon: 'football-outline', title: t('about.whatIs'), text: t('about.whatIsText') },
    { icon: 'ban-outline', title: t('about.noMoney'), text: t('about.noMoneyText'), highlight: true },
    { icon: 'wallet-outline', title: t('about.credits'), text: t('about.creditsText') },
    { icon: 'receipt-outline', title: t('about.coupons'), text: t('about.couponsText') },
    { icon: 'star-outline', title: t('about.premium'), text: t('about.premiumText') },
    { icon: 'person-outline', title: t('about.age'), text: t('about.ageText') },
    { icon: 'heart-outline', title: t('about.help'), text: t('about.helpText') },
  ];

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <TouchableOpacity style={styles.tour} onPress={() => navigation.navigate('Tour')} activeOpacity={0.85}>
        <Ionicons name="play-circle-outline" size={22} color={colors.primary} />
        <Text style={styles.tourText}>{t('tour.replay')}</Text>
        <Ionicons name="chevron-forward" size={18} color={colors.primary} />
      </TouchableOpacity>
      {sections.map((s) => (
        <Card key={s.title} style={s.highlight ? { ...styles.card, ...styles.highlight } : styles.card}>
          <View style={styles.head}>
            <Ionicons name={s.icon} size={20} color={s.highlight ? colors.danger : colors.primary} />
            <Text style={styles.title}>{s.title}</Text>
          </View>
          <Text style={styles.text}>{s.text}</Text>
        </Card>
      ))}

      <Card style={styles.card}>
        {[
          { label: t('about.terms'), url: TERMS_URL },
          { label: t('about.privacy'), url: PRIVACY_URL },
        ].map((l) => (
          <TouchableOpacity key={l.url} style={styles.link} onPress={() => Linking.openURL(l.url)}>
            <Text style={styles.linkText}>{l.label}</Text>
            <Ionicons name="open-outline" size={16} color={colors.primary} />
          </TouchableOpacity>
        ))}
      </Card>
      <Text style={styles.version}>{t('about.version', { version: appJson.expo.version })}</Text>
    </ScrollView>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    container: { flex: 1, backgroundColor: colors.background },
    content: { padding: spacing.lg, gap: spacing.md, width: '100%', maxWidth: 760, alignSelf: 'center' },
    card: { marginBottom: 0 },
    highlight: { borderColor: colors.danger, borderWidth: 1.5 },
    head: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, marginBottom: spacing.xs },
    title: { fontSize: 16, fontWeight: '700', color: colors.text },
    text: { fontSize: 14, color: colors.textSecondary, lineHeight: 20 },
    link: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingVertical: spacing.sm },
    linkText: { color: colors.primary, fontWeight: '700', fontSize: 15 },
    tour: {
      flexDirection: 'row', alignItems: 'center', gap: spacing.sm, padding: spacing.lg,
      borderRadius: 16, borderWidth: 1.5, borderColor: colors.primary, backgroundColor: colors.card,
    },
    tourText: { flex: 1, color: colors.primary, fontWeight: '700', fontSize: 15 },
    version: { textAlign: 'center', color: colors.textLight, fontSize: 12, marginBottom: spacing.lg },
  });
}
