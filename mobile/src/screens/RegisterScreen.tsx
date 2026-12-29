import { useMemo, useRef, useState } from 'react';
import { KeyboardAvoidingView, Linking, Platform, ScrollView, StyleSheet, Text, TextInput, TouchableOpacity, View, type TextInputInstance } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { Button } from '../components/ui';
import { AuthHero } from '../components/auth/AuthHero';
import { AuthField } from '../components/auth/AuthField';
import { AuthMessage } from '../components/auth/AuthMessage';
import { PRIVACY_URL, TERMS_URL } from '../config';
import { useTranslation } from '../i18n';
import { authService } from '../services/authService';
import { setSessionToken } from '../services/session';
import { spacing, useTheme } from '../theme';
import { authErrorMessage, extractError } from '../utils/errors';
import { createAuthStyles } from './LoginScreen';

interface Props {
  onSuccess: () => void;
  onLogin: () => void;
}

export function RegisterScreen({ onSuccess, onLogin }: Props) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => ({ ...createAuthStyles(colors), ...createStyles(colors) }), [colors]);
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [ageConfirmed, setAgeConfirmed] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const emailRef = useRef<TextInputInstance>(null);
  const passwordRef = useRef<TextInputInstance>(null);

  // "{{terms}}" and "{{privacy}}" in the sentence become links; the word order differs per language
  const consentParts = t('auth.ageConfirm').split(/(\{\{terms\}\}|\{\{privacy\}\})/).filter(Boolean);
  const consentLabel = t('auth.ageConfirm', { terms: t('auth.ageTermsLink'), privacy: t('auth.agePrivacyLink') });

  const register = async () => {
    setError('');
    if (!username.trim() || !email.trim() || !password) {
      setError(t('auth.fillAll'));
      return;
    }
    if (!ageConfirmed) {
      setError(t('auth.ageRequired'));
      return;
    }
    setLoading(true);
    try {
      const { data } = await authService.register(username.trim(), email.trim(), password, ageConfirmed, ageConfirmed);
      await setSessionToken(data.token);
      onSuccess();
    } catch (e) {
      const status = (e as { response?: { status?: number } }).response?.status;
      setError(status === 409 || status === 400 ? extractError(e) : authErrorMessage(e, t('auth.registerError'), t));
    } finally {
      setLoading(false);
    }
  };

  return (
    <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView style={styles.flex} contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">
        <AuthHero
          compact
          icon="person-add"
          title={t('auth.registerTitle')}
          subtitle={t('auth.registerHeroSubtitle')}
          onBack={onLogin}
          backLabel={t('auth.signIn')}
        />

        <View style={styles.card}>
          <AuthField
            icon="person-outline"
            placeholder={t('auth.username')}
            value={username}
            onChangeText={setUsername}
            autoCapitalize="none"
            autoComplete="username"
            returnKeyType="next"
            onSubmitEditing={() => emailRef.current?.focus()}
          />
          <AuthField
            ref={emailRef}
            icon="mail-outline"
            placeholder={t('auth.email')}
            value={email}
            onChangeText={setEmail}
            autoCapitalize="none"
            autoComplete="email"
            keyboardType="email-address"
            returnKeyType="next"
            onSubmitEditing={() => passwordRef.current?.focus()}
          />
          <AuthField
            ref={passwordRef}
            icon="lock-closed-outline"
            password
            placeholder={t('auth.passwordHint')}
            value={password}
            onChangeText={setPassword}
            autoComplete="new-password"
            textContentType="newPassword"
            returnKeyType="done"
          />

          <View style={styles.checkRow}>
            <TouchableOpacity
              onPress={() => setAgeConfirmed((v) => !v)}
              accessibilityRole="checkbox"
              accessibilityState={{ checked: ageConfirmed }}
              accessibilityLabel={consentLabel}
              hitSlop={8}
            >
              <Ionicons
                name={ageConfirmed ? 'checkbox' : 'square-outline'}
                size={22}
                color={ageConfirmed ? colors.primary : colors.textSecondary}
              />
            </TouchableOpacity>
            <Text style={styles.checkText} onPress={() => setAgeConfirmed((v) => !v)}>
              {consentParts.map((part, i) =>
                part === '{{terms}}' ? (
                  <Text key={i} style={styles.checkLink} onPress={() => Linking.openURL(TERMS_URL)} accessibilityRole="link">
                    {t('auth.ageTermsLink')}
                  </Text>
                ) : part === '{{privacy}}' ? (
                  <Text key={i} style={styles.checkLink} onPress={() => Linking.openURL(PRIVACY_URL)} accessibilityRole="link">
                    {t('auth.agePrivacyLink')}
                  </Text>
                ) : (
                  part
                ),
              )}
            </Text>
          </View>

          {error ? <AuthMessage text={error} /> : null}
          <Button title={t('auth.registerBtn')} onPress={register} loading={loading} size="lg" />

          <View style={styles.switchRow}>
            <Text style={styles.muted}>{t('auth.haveAccount')}</Text>
            <TouchableOpacity onPress={onLogin} hitSlop={8}>
              <Text style={styles.link}>{t('auth.signIn')}</Text>
            </TouchableOpacity>
          </View>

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
    checkRow: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.sm, marginTop: 2, marginBottom: spacing.md },
    checkText: { flex: 1, fontSize: 14, lineHeight: 20, color: colors.text, fontWeight: '600' },
    checkLink: { color: colors.primary, fontWeight: '700', textDecorationLine: 'underline' },
    note: {
      flexDirection: 'row', gap: 6, marginTop: spacing.lg, paddingTop: spacing.md,
      borderTopWidth: 1, borderTopColor: colors.borderLight,
    },
    noteText: { flex: 1, fontSize: 12, lineHeight: 17, color: colors.textSecondary },
  });
}
