import { useMemo } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { shareApp } from '../utils/shareApp';

/** "Invite friends" card: the user's code and a button that opens the share sheet with the invite. */
export function ShareAppCard({ code, style }: { code?: string | null; style?: object }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  return (
    <View style={style}>
      <View style={styles.invite}>
        <View style={styles.inviteIcon}>
          <Ionicons name="share-social" size={22} color={colors.hero} />
        </View>
        <View style={{ flex: 1 }}>
          <Text style={styles.inviteTitle}>{t('share.cardTitle')}</Text>
          <Text style={styles.inviteText}>{t('share.cardText')}</Text>
          {code ? <Text style={styles.inviteCode}>{code}</Text> : null}
        </View>
      </View>
      <TouchableOpacity style={styles.inviteBtn} onPress={() => shareApp(t, code)} activeOpacity={0.85}>
        <Ionicons name="paper-plane" size={17} color={colors.onSelection} />
        <Text style={styles.inviteBtnText}>{t('share.button')}</Text>
      </TouchableOpacity>
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    invite: {
      flexDirection: 'row', gap: spacing.md,
      padding: spacing.lg, paddingBottom: spacing.md, borderTopLeftRadius: radius.lg, borderTopRightRadius: radius.lg,
      backgroundColor: colors.hero,
    },
    inviteIcon: {
      width: 44, height: 44, borderRadius: 22, backgroundColor: colors.selection,
      alignItems: 'center', justifyContent: 'center',
    },
    inviteTitle: { color: colors.onHero, fontSize: 16, fontWeight: '800' },
    inviteText: { color: colors.onHeroMuted, fontSize: 13, marginTop: 2, lineHeight: 18 },
    inviteCode: { color: colors.selection, fontSize: 15, fontWeight: '800', marginTop: spacing.sm, letterSpacing: 1 },
    inviteBtn: {
      flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 8,
      paddingVertical: 13, borderBottomLeftRadius: radius.lg, borderBottomRightRadius: radius.lg,
      backgroundColor: colors.selection,
    },
    inviteBtnText: { color: colors.onSelection, fontWeight: '800', fontSize: 15 },
  });
