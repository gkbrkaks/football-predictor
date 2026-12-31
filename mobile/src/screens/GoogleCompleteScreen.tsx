import { useEffect, useMemo, useState } from 'react';
import { KeyboardAvoidingView, Platform, ScrollView, StyleSheet, Text, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { Button } from '../components/ui';
import { AuthHero } from '../components/auth/AuthHero';
import { AuthField } from '../components/auth/AuthField';
import { AuthMessage } from '../components/auth/AuthMessage';
import { ConsentCheckbox } from '../components/auth/ConsentCheckbox';
import type { GooglePendingSignup } from '../auth/googleAuth';
import { useTranslation } from '../i18n';
import { authService } from '../services/authService';
import { setSessionToken } from '../services/session';
import { spacing, useTheme } from '../theme';
import { extractError } from '../utils/errors';
import { createAuthStyles } from './LoginScreen';

const VALID = /^[\p{L}\p{N}._]{3,20}$/u;

/** After the first Google sign-in: confirm (or change) the suggested username and accept the terms. */
export function GoogleCompleteScreen({
  pending,
  onSuccess,
  onCancel,
}: {
  pending: GooglePendingSignup;
  onSuccess: () => void;
  onCancel: () => void;
}) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => ({ ...createAuthStyles(colors), ...createStyles(colors) }), [colors]);
  const [username, setUsername] = useState(pending.suggestedUsername);
  const [accepted, setAccepted] = useState(false);
  const [availability, setAvailability] = useState<'checking' | 'free' | 'taken' | 'invalid' | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  // live "uygun / alınmış" under the field
  useEffect(() => {
    const name = username.trim();
    if (!VALID.test(name)) {
      setAvailability(name ? 'invalid' : null);
      return;
    }
    setAvailability('checking');
    const timer = setTimeout(() => {
      authService
        .usernameAvailable(name)
        .then(({ data }) => setAvailability(data.available ? 'free' : data.valid ? 'taken' : 'invalid'))
        .catch(() => setAvailability(null));
    }, 350);
    return () => clearTimeout(timer);
  }, [username]);

  const submit = async () => {
    setError('');
    if (!VALID.test(username.trim())) {
      setError(t('google.usernameRules'));
      return;
    }
    if (!accepted) {
      setError(t('auth.ageRequired'));
      return;
    }
    setLoading(true);
    try {
      const { data } = await authService.googleComplete(pending.signupToken, username.trim(), true);
      await setSessionToken(data.token);
      onSuccess();
    } catch (e) {
      setError(extractError(e));
    } finally {
      setLoading(false);
    }
  };

  const hint =
    availability === 'free' ? { icon: 'checkmark-circle' as const, color: colors.success, text: t('google.usernameFree') }
      : availability === 'taken' ? { icon: 'close-circle' as const, color: colors.danger, text: t('google.usernameTaken') }
        : availability === 'invalid' ? { icon: 'information-circle' as const, color: colors.textSecondary, text: t('google.usernameRules') }
          : null;

  return (
    <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView style={styles.flex} contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">
        <AuthHero compact icon="sparkles" title={t('google.completeTitle')} subtitle={pending.email}
          onBack={onCancel} backLabel={t('common.back')} />
        <View style={styles.card}>
          <Text style={styles.label}>{t('google.usernameLabel')}</Text>
          <AuthField
            icon="person-outline"
            placeholder={t('auth.username')}
            value={username}
            onChangeText={setUsername}
            autoCapitalize="none"
            autoComplete="username"
            maxLength={20}
          />
          {hint && (
            <View style={styles.hint}>
              <Ionicons name={hint.icon} size={16} color={hint.color} />
              <Text style={[styles.hintText, { color: hint.color }]}>{hint.text}</Text>
            </View>
          )}
          <Text style={styles.small}>{t('google.usernameLater')}</Text>
          <ConsentCheckbox checked={accepted} onChange={setAccepted} />
          {error ? <AuthMessage text={error} /> : null}
          <Button title={t('google.start')} onPress={submit} loading={loading} size="lg" disabled={availability === 'taken'} />
          <View style={styles.note}>
            <Ionicons name="information-circle-outline" size={16} color={colors.textSecondary} />
            <Text style={styles.noteText}>{t('auth.noRealMoneyNote')}</Text>
          </View>
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    label: { fontSize: 14, fontWeight: '700', color: colors.text, marginBottom: spacing.sm },
    hint: { flexDirection: 'row', alignItems: 'center', gap: 6, marginTop: -4, marginBottom: spacing.sm },
    hintText: { fontSize: 13, fontWeight: '600', flex: 1 },
    small: { fontSize: 12, color: colors.textSecondary, marginBottom: spacing.md },
    note: {
      flexDirection: 'row', gap: 6, marginTop: spacing.lg, paddingTop: spacing.md,
      borderTopWidth: 1, borderTopColor: colors.borderLight,
    },
    noteText: { flex: 1, fontSize: 12, lineHeight: 17, color: colors.textSecondary },
  });
}
