import { useCallback, useEffect, useMemo, useState } from 'react';
import { Alert, StyleSheet, Text, TextInput, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { Button, Card } from './ui';
import { useTranslation } from '../i18n';
import { profileService } from '../services/profileService';
import { spacing, useTheme } from '../theme';
import { extractError } from '../utils/errors';
import type { ProfileMe } from '../types';

const VALID = /^[\p{L}\p{N}._]{3,20}$/u;

/** Settings → username, changeable once every 30 days. */
export function UsernameSettingsCard() {
  const { t, dateLocale } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [profile, setProfile] = useState<ProfileMe | null>(null);
  const [editing, setEditing] = useState(false);
  const [value, setValue] = useState('');
  const [saving, setSaving] = useState(false);

  const load = useCallback(() => {
    profileService.getMe().then(({ data }) => setProfile(data)).catch(() => undefined);
  }, []);
  useEffect(load, [load]);

  if (!profile) return null;
  const lockedUntil = profile.usernameChangeAvailableAt ? new Date(profile.usernameChangeAvailableAt) : null;

  const save = async () => {
    const name = value.trim();
    if (!VALID.test(name)) {
      Alert.alert(t('common.error'), t('google.usernameRules'));
      return;
    }
    setSaving(true);
    try {
      const { data } = await profileService.changeUsername(name);
      setProfile(data);
      setEditing(false);
      Alert.alert(t('settings.username'), t('settings.usernameChanged', { username: data.username }));
    } catch (e) {
      Alert.alert(t('common.error'), extractError(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Card style={styles.card}>
      <Text style={styles.title}>{t('settings.username')}</Text>
      {editing ? (
        <>
          <TextInput
            style={styles.input}
            value={value}
            onChangeText={setValue}
            autoCapitalize="none"
            autoCorrect={false}
            maxLength={20}
            placeholder={t('auth.username')}
            placeholderTextColor={colors.textLight}
          />
          <Text style={styles.hint}>{t('settings.usernameHint')}</Text>
          <View style={styles.row}>
            <Button title={t('common.cancel')} variant="outline" onPress={() => setEditing(false)} fullWidth={false} style={{ flex: 1 }} />
            <Button title={t('common.save')} onPress={save} loading={saving} fullWidth={false} style={{ flex: 1 }} />
          </View>
        </>
      ) : (
        <>
          <View style={styles.current}>
            <Ionicons name="person-circle-outline" size={22} color={colors.primary} />
            <Text style={styles.name}>{profile.username}</Text>
            {!lockedUntil && (
              <TouchableOpacity onPress={() => { setValue(profile.username); setEditing(true); }} hitSlop={8}>
                <Text style={styles.link}>{t('settings.usernameChange')}</Text>
              </TouchableOpacity>
            )}
          </View>
          <Text style={styles.hint}>
            {lockedUntil
              ? t('settings.usernameLocked', { date: lockedUntil.toLocaleDateString(dateLocale) })
              : t('settings.usernameHint')}
          </Text>
        </>
      )}
    </Card>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: { marginBottom: 0 },
    title: { fontSize: 17, fontWeight: '700', color: colors.text, marginBottom: spacing.sm },
    current: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, paddingVertical: spacing.xs },
    name: { flex: 1, fontSize: 16, fontWeight: '700', color: colors.text },
    link: { color: colors.primary, fontWeight: '700', fontSize: 15 },
    input: {
      borderWidth: 1, borderColor: colors.border, borderRadius: 12, paddingHorizontal: spacing.md,
      paddingVertical: 10, fontSize: 16, color: colors.text, backgroundColor: colors.background,
    },
    hint: { fontSize: 13, color: colors.textSecondary, marginTop: spacing.sm, marginBottom: spacing.sm, lineHeight: 18 },
    row: { flexDirection: 'row', gap: spacing.sm },
  });
}
