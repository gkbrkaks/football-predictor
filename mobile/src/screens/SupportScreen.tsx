import { useMemo, useState } from 'react';
import { KeyboardAvoidingView, Platform, ScrollView, StyleSheet, Text, TextInput, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useNavigation } from '@react-navigation/native';
import { useTranslation } from '../i18n';
import { spacing, useTheme } from '../theme';
import { Button, Card } from '../components/ui';
import { InlineError } from '../components/InlineError';
import { supportService, type SupportCategory } from '../services/supportService';
import { extractError } from '../utils/errors';

const CATEGORIES: { key: SupportCategory; icon: keyof typeof Ionicons.glyphMap }[] = [
  { key: 'BUG', icon: 'bug-outline' },
  { key: 'PREMIUM', icon: 'star-outline' },
  { key: 'IDEA', icon: 'bulb-outline' },
  { key: 'ACCOUNT', icon: 'person-outline' },
  { key: 'OTHER', icon: 'chatbubble-ellipses-outline' },
];
const MIN = 10;
const MAX = 2000;

/** "Bize yazın": message to support; reply comes by e-mail. */
export function SupportScreen() {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const navigation = useNavigation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [category, setCategory] = useState<SupportCategory | null>(null);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [sent, setSent] = useState(false);

  const length = message.trim().length;
  const canSend = !!category && length >= MIN && !busy;

  const send = async () => {
    if (!category) return;
    setBusy(true);
    setError(null);
    try {
      await supportService.send(category, message.trim());
      setSent(true);
    } catch (e) {
      setError(extractError(e));
    } finally {
      setBusy(false);
    }
  };

  if (sent) {
    return (
      <View style={[styles.container, styles.center]}>
        <Ionicons name="checkmark-circle" size={56} color={colors.success} />
        <Text style={styles.doneTitle}>{t('support.doneTitle')}</Text>
        <Text style={styles.doneText}>{t('support.doneText')}</Text>
        <Button title={t('common.back')} onPress={() => navigation.goBack()} style={styles.doneButton} />
      </View>
    );
  }

  return (
    <KeyboardAvoidingView style={styles.container} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
        <Text style={styles.intro}>{t('support.intro')}</Text>

        <Card>
          <Text style={styles.label}>{t('support.categoryLabel')}</Text>
          <View style={styles.chips}>
            {CATEGORIES.map((c) => {
              const selected = category === c.key;
              return (
                <TouchableOpacity
                  key={c.key}
                  style={[styles.chip, selected && styles.chipSelected]}
                  onPress={() => setCategory(c.key)}
                  accessibilityRole="radio"
                  accessibilityState={{ selected }}
                >
                  <Ionicons name={c.icon} size={16} color={selected ? '#FFFFFF' : colors.textSecondary} />
                  <Text style={[styles.chipText, selected && styles.chipTextSelected]}>{t(`support.cat${c.key}`)}</Text>
                </TouchableOpacity>
              );
            })}
          </View>

          <Text style={[styles.label, { marginTop: spacing.md }]}>{t('support.messageLabel')}</Text>
          <TextInput
            style={styles.input}
            value={message}
            onChangeText={(v) => setMessage(v.slice(0, MAX))}
            placeholder={t('support.placeholder')}
            placeholderTextColor={colors.textLight}
            multiline
            textAlignVertical="top"
            maxLength={MAX}
          />
          <Text style={styles.counter}>
            {length < MIN ? t('support.minChars', { count: MIN - length }) : `${message.length} / ${MAX}`}
          </Text>
          <Text style={styles.hint}>{t('support.privacyHint')}</Text>

          {error ? <InlineError message={error} /> : null}
          <Button title={t('support.send')} onPress={send} disabled={!canSend} loading={busy} />
        </Card>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    container: { flex: 1, backgroundColor: colors.background },
    center: { alignItems: 'center', justifyContent: 'center', padding: spacing.xl },
    content: { padding: spacing.lg, gap: spacing.md, width: '100%', maxWidth: 760, alignSelf: 'center' },
    intro: { color: colors.textSecondary, fontSize: 14, lineHeight: 20 },
    label: { color: colors.text, fontWeight: '700', fontSize: 14, marginBottom: spacing.sm },
    chips: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
    chip: {
      flexDirection: 'row', alignItems: 'center', gap: 6, paddingHorizontal: 12, paddingVertical: 8,
      borderRadius: 999, borderWidth: 1, borderColor: colors.border, backgroundColor: colors.surface,
    },
    chipSelected: { backgroundColor: colors.primary, borderColor: colors.primary },
    chipText: { color: colors.textSecondary, fontWeight: '600', fontSize: 13 },
    chipTextSelected: { color: '#FFFFFF' },
    input: {
      minHeight: 140, borderWidth: 1, borderColor: colors.border, borderRadius: 12, padding: spacing.md,
      backgroundColor: colors.surface, color: colors.text, fontSize: 15,
    },
    counter: { color: colors.textLight, fontSize: 12, textAlign: 'right', marginTop: 4 },
    hint: { color: colors.textLight, fontSize: 12, lineHeight: 17, marginVertical: spacing.sm },
    doneTitle: { color: colors.text, fontSize: 20, fontWeight: '800', marginTop: spacing.md, textAlign: 'center' },
    doneText: { color: colors.textSecondary, fontSize: 14, lineHeight: 20, marginTop: spacing.sm, textAlign: 'center', maxWidth: 420 },
    doneButton: { marginTop: spacing.lg, minWidth: 180 },
  });
}
