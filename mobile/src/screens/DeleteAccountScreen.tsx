import { useMemo, useState } from 'react';
import { Alert, KeyboardAvoidingView, Linking, Platform, ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useTranslation } from '../i18n';
import { spacing, useTheme } from '../theme';
import { Button, Card, Input } from '../components/ui';
import { usePremium } from '../premium/PremiumContext';
import { accountService } from '../services/accountService';
import { extractError } from '../utils/errors';

const STORE_SUBSCRIPTIONS_URL = Platform.select({
  ios: 'https://apps.apple.com/account/subscriptions',
  default: 'https://play.google.com/store/account/subscriptions',
});

/** Permanent account deletion (App Store 5.1.1(v) / Google Play data deletion requirement). */
export function DeleteAccountScreen({ onDeleted }: { onDeleted: () => void }) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const { status } = usePremium();
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Any store subscription that may still bill (also expired-but-renewing / billing retry states).
  const hasSubscription = !!status?.platform && (status.premium || status.autoRenew || status.billingIssue);
  const manageUrl = status?.manageUrl ?? STORE_SUBSCRIPTIONS_URL;

  const doDelete = async () => {
    setBusy(true);
    setError(null);
    try {
      await accountService.delete(password);
      Alert.alert(t('deleteAccount.title'), t('deleteAccount.done'));
      onDeleted();
    } catch (e) {
      const code = (e as { response?: { data?: { code?: string } } }).response?.data?.code;
      setError(code === 'WRONG_PASSWORD' ? t('deleteAccount.wrongPassword') : extractError(e));
      setBusy(false);
    }
  };

  const confirm = () => {
    if (Platform.OS === 'web') {
      // eslint-disable-next-line no-alert
      if (globalThis.confirm?.(t('deleteAccount.confirmText'))) doDelete();
      return;
    }
    Alert.alert(t('deleteAccount.confirmTitle'), t('deleteAccount.confirmText'), [
      { text: t('common.cancel'), style: 'cancel' },
      { text: t('deleteAccount.confirmYes'), style: 'destructive', onPress: doDelete },
    ]);
  };

  return (
    <KeyboardAvoidingView style={styles.container} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
        <View style={styles.hero}>
          <Ionicons name="warning" size={32} color={colors.danger} />
          <Text style={styles.intro}>{t('deleteAccount.intro')}</Text>
        </View>

        {hasSubscription && (
          <Card style={StyleSheet.flatten([styles.card, styles.warnCard])}>
            <Text style={styles.warnTitle}>{t('deleteAccount.subscriptionTitle')}</Text>
            <Text style={styles.text}>{t('deleteAccount.subscriptionText')}</Text>
            <TouchableOpacity style={styles.manageBtn} onPress={() => Linking.openURL(manageUrl)}>
              <Ionicons name="open-outline" size={16} color={colors.primary} />
              <Text style={styles.manageText}>{t('deleteAccount.manage')}</Text>
            </TouchableOpacity>
          </Card>
        )}

        <Card style={styles.card}>
          <Text style={styles.title}>{t('deleteAccount.whatDeleted')}</Text>
          {(['item1', 'item2', 'item3', 'item4'] as const).map((k) => (
            <View key={k} style={styles.row}>
              <Ionicons name="close-circle" size={16} color={colors.danger} />
              <Text style={styles.text}>{t(`deleteAccount.${k}`)}</Text>
            </View>
          ))}
        </Card>

        <Card style={styles.card}>
          <Text style={styles.title}>{t('deleteAccount.leaguesTitle')}</Text>
          <Text style={styles.text}>{t('deleteAccount.leaguesText')}</Text>
        </Card>

        <Card style={styles.card}>
          <Text style={styles.title}>{t('deleteAccount.password')}</Text>
          <Input value={password} onChangeText={setPassword} secureTextEntry autoCapitalize="none" placeholder="••••••••" />
          {error && <Text style={styles.error}>{error}</Text>}
          <Button
            title={t('deleteAccount.confirm')}
            variant="danger"
            onPress={confirm}
            disabled={password.length === 0}
            loading={busy}
            style={{ marginTop: spacing.md }}
          />
        </Card>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    container: { flex: 1, backgroundColor: colors.background },
    content: { padding: spacing.lg, gap: spacing.md, width: '100%', maxWidth: 760, alignSelf: 'center' },
    hero: { alignItems: 'center', gap: spacing.sm, paddingVertical: spacing.sm },
    intro: { fontSize: 15, fontWeight: '600', color: colors.text, textAlign: 'center' },
    card: { marginBottom: 0 },
    warnCard: { borderColor: colors.danger, borderWidth: 1.5 },
    warnTitle: { fontSize: 16, fontWeight: '700', color: colors.danger, marginBottom: spacing.xs },
    title: { fontSize: 16, fontWeight: '700', color: colors.text, marginBottom: spacing.sm },
    text: { flex: 1, fontSize: 14, color: colors.textSecondary, lineHeight: 20 },
    row: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.sm, marginBottom: spacing.xs },
    manageBtn: { flexDirection: 'row', alignItems: 'center', gap: 6, marginTop: spacing.md },
    manageText: { color: colors.primary, fontWeight: '700', fontSize: 15 },
    error: { color: colors.danger, marginTop: spacing.sm, fontSize: 14 },
  });
}
