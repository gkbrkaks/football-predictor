import { useEffect, useMemo, useState } from 'react';
import { StyleSheet, Switch, Text, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { spacing, useTheme } from '../theme';
import { Card } from './ui';
import { profileService } from '../services/profileService';

/** Settings → Privacy: whether premium friends may see my coupons. */
export function PrivacySettingsCard() {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [share, setShare] = useState<boolean | null>(null);

  useEffect(() => {
    profileService.getMe().then(({ data }) => setShare(data.shareCoupons ?? true)).catch(() => setShare(true));
  }, []);

  const toggle = async (value: boolean) => {
    const before = share;
    setShare(value);
    try {
      const { data } = await profileService.updateShareCoupons(value);
      setShare(data.shareCoupons ?? value);
    } catch {
      setShare(before);
    }
  };

  return (
    <Card style={styles.card}>
      <Text style={styles.title}>{t('privacy.title')}</Text>
      <View style={styles.row}>
        <Ionicons name="receipt-outline" size={20} color={colors.primaryLight} />
        <View style={{ flex: 1 }}>
          <Text style={styles.label}>{t('privacy.shareCoupons')}</Text>
          <Text style={styles.hint}>{t('privacy.shareCouponsHint')}</Text>
        </View>
        <Switch
          value={share ?? true}
          disabled={share == null}
          onValueChange={toggle}
          trackColor={{ true: colors.primaryLight, false: colors.border }}
        />
      </View>
    </Card>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: { marginBottom: 0 },
    title: { fontSize: 17, fontWeight: '700', color: colors.text, marginBottom: spacing.sm },
    row: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    label: { color: colors.text, fontSize: 15 },
    hint: { color: colors.textSecondary, fontSize: 12.5, marginTop: 2, lineHeight: 17 },
  });
}
