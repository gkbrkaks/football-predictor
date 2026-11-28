import { useState } from 'react';
import { KeyboardAvoidingView, Platform, ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Ionicons } from '@expo/vector-icons';
import * as SecureStore from 'expo-secure-store';
import { Button, Input } from '../components/ui';
import { useTranslation } from '../i18n';
import { authService } from '../services/authService';
import { colors, radius, spacing } from '../theme';

interface Props {
  onSuccess: () => void;
  onLogin: () => void;
}

export function RegisterScreen({ onSuccess, onLogin }: Props) {
  const { t } = useTranslation();
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [ageConfirmed, setAgeConfirmed] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const register = async () => {
    setError('');
    if (!ageConfirmed) {
      setError(t('auth.ageRequired'));
      return;
    }
    setLoading(true);
    try {
      const { data } = await authService.register(username, email, password, ageConfirmed);
      await SecureStore.setItemAsync('token', data.token);
      onSuccess();
    } catch {
      setError(t('auth.registerError'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <SafeAreaView style={styles.safe}>
      <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <ScrollView contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">
          <View style={styles.hero}>
            <View style={styles.logoCircle}>
              <Ionicons name="person-add" size={32} color={colors.textInverse} />
            </View>
            <Text style={styles.brand}>{t('auth.registerTitle')}</Text>
            <Text style={styles.tagline}>{t('auth.registerSubtitle')}</Text>
          </View>

          <View style={styles.form}>
            <Input placeholder={t('auth.username')} value={username} onChangeText={setUsername} />
            <Input placeholder={t('auth.email')} value={email} onChangeText={setEmail} autoCapitalize="none" keyboardType="email-address" />
            <Input placeholder={t('auth.password')} value={password} onChangeText={setPassword} secureTextEntry />
            <TouchableOpacity
              style={styles.checkRow}
              onPress={() => setAgeConfirmed((v) => !v)}
              accessibilityRole="checkbox"
              accessibilityState={{ checked: ageConfirmed }}
            >
              <Ionicons
                name={ageConfirmed ? 'checkbox' : 'square-outline'}
                size={22}
                color={ageConfirmed ? colors.primary : colors.textSecondary}
              />
              <Text style={styles.checkText}>{t('auth.ageConfirm')}</Text>
            </TouchableOpacity>
            {error ? <Text style={styles.error}>{error}</Text> : null}
            <Button title={t('auth.registerBtn')} onPress={register} loading={loading} />
            <Button title={t('auth.hasAccount')} onPress={onLogin} variant="ghost" style={{ marginTop: spacing.sm }} />
            <View style={styles.note}>
              <Ionicons name="information-circle-outline" size={16} color={colors.textSecondary} />
              <Text style={styles.noteText}>{t('auth.noRealMoneyNote')}</Text>
            </View>
          </View>
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: colors.background },
  flex: { flex: 1 },
  scroll: { flexGrow: 1, width: '100%', maxWidth: 480, alignSelf: 'center' },
  hero: {
    backgroundColor: colors.primary,
    paddingTop: spacing.xxl,
    paddingBottom: spacing.xxxl * 2,
    paddingHorizontal: spacing.xxl,
    borderBottomLeftRadius: radius.xl,
    borderBottomRightRadius: radius.xl,
    alignItems: 'center',
  },
  logoCircle: {
    width: 64,
    height: 64,
    borderRadius: 32,
    backgroundColor: 'rgba(255,255,255,0.15)',
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: spacing.lg,
  },
  brand: { fontSize: 24, fontWeight: '800', color: colors.textInverse },
  tagline: { fontSize: 14, color: 'rgba(255,255,255,0.75)', marginTop: spacing.sm, textAlign: 'center' },
  form: {
    marginHorizontal: spacing.lg,
    marginTop: -spacing.xxxl,
    padding: spacing.xl,
    backgroundColor: colors.card,
    borderRadius: radius.xl,
    borderWidth: 1,
    borderColor: colors.borderLight,
    shadowColor: '#0D1F17',
    shadowOffset: { width: 0, height: 8 },
    shadowOpacity: 0.08,
    shadowRadius: 24,
    elevation: 4,
  },
  error: { color: colors.danger, marginBottom: spacing.md, fontSize: 14 },
  checkRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, marginBottom: spacing.md },
  checkText: { fontSize: 14, color: colors.text, fontWeight: '600' },
  note: { flexDirection: 'row', gap: 6, marginTop: spacing.md },
  noteText: { flex: 1, fontSize: 12, lineHeight: 17, color: colors.textSecondary },
});
