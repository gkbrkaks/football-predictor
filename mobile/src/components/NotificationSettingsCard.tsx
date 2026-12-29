import { useCallback, useEffect, useMemo, useState } from 'react';
import { AppState, Platform, StyleSheet, Switch, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { spacing, useTheme } from '../theme';
import { Card } from './ui';
import { deviceService, type NotificationSettings } from '../services/deviceService';
import { getPermission, openSystemSettings, registerDevice, requestPermission, type PushPermission } from '../push/push';

const ROWS: { key: keyof NotificationSettings; icon: keyof typeof Ionicons.glyphMap }[] = [
  { key: 'coupons', icon: 'receipt-outline' },
  { key: 'credits', icon: 'wallet-outline' },
  { key: 'friends', icon: 'people-outline' },
  { key: 'leagues', icon: 'trophy-outline' },
  { key: 'following', icon: 'star-outline' },
];

/** Settings → Notifications: phone permission + push categories (stored on the server). */
export function NotificationSettingsCard() {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [settings, setSettings] = useState<NotificationSettings | null>(null);
  const [permission, setPermission] = useState<PushPermission>('undetermined');

  const refreshPermission = useCallback(() => {
    getPermission().then(setPermission).catch(() => setPermission('unavailable'));
  }, []);

  useEffect(() => {
    deviceService.settings().then(({ data }) => setSettings(data)).catch(() => undefined);
    refreshPermission();
    // coming back from the phone's settings app
    const sub = AppState.addEventListener('change', (s) => s === 'active' && refreshPermission());
    return () => sub.remove();
  }, [refreshPermission]);

  const toggle = async (key: keyof NotificationSettings, value: boolean) => {
    if (!settings) return;
    const next = { ...settings, [key]: value };
    setSettings(next);
    try {
      const { data } = await deviceService.updateSettings(next);
      setSettings(data);
    } catch {
      setSettings(settings); // revert
    }
  };

  const enable = async () => {
    if (permission === 'denied') {
      openSystemSettings();
      return;
    }
    const result = await requestPermission();
    setPermission(result);
    if (result === 'granted') registerDevice().catch(() => undefined);
  };

  return (
    <Card style={styles.card}>
      <Text style={styles.title}>{t('push.sectionTitle')}</Text>
      <Text style={styles.hint}>{t('push.sectionHint')}</Text>

      {permission === 'unavailable' ? (
        <Text style={styles.note}>{t(Platform.OS === 'web' ? 'push.webNote' : 'push.unavailable')}</Text>
      ) : permission !== 'granted' ? (
        <View style={styles.offBox}>
          <Ionicons name="notifications-off-outline" size={18} color={colors.warning} />
          <Text style={styles.offText}>{t('push.off')}</Text>
          <TouchableOpacity onPress={enable} hitSlop={8}>
            <Text style={styles.link}>{permission === 'denied' ? t('push.openSettings') : t('push.enable')}</Text>
          </TouchableOpacity>
        </View>
      ) : null}

      {ROWS.map(({ key, icon }) => (
        <View key={key} style={styles.row}>
          <Ionicons name={icon} size={20} color={colors.primaryLight} />
          <Text style={styles.label}>{t(`push.${key}`)}</Text>
          <Switch
            value={settings?.[key] ?? true}
            disabled={!settings}
            onValueChange={(v) => toggle(key, v)}
            trackColor={{ true: colors.primaryLight, false: colors.border }}
          />
        </View>
      ))}
    </Card>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: { marginBottom: 0 },
    title: { fontSize: 17, fontWeight: '700', color: colors.text, marginBottom: spacing.xs },
    hint: { fontSize: 13, color: colors.textSecondary, marginBottom: spacing.md, lineHeight: 18 },
    note: { fontSize: 12.5, color: colors.textSecondary, marginBottom: spacing.sm, lineHeight: 17 },
    offBox: {
      flexDirection: 'row', alignItems: 'center', gap: spacing.sm, padding: spacing.sm, borderRadius: 12,
      backgroundColor: colors.warningBg, marginBottom: spacing.sm, flexWrap: 'wrap',
    },
    offText: { flex: 1, color: colors.text, fontSize: 13.5, fontWeight: '600' },
    link: { color: colors.primaryLight, fontWeight: '800', fontSize: 13.5 },
    row: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, paddingVertical: 8 },
    label: { flex: 1, color: colors.text, fontSize: 15 },
  });
}
