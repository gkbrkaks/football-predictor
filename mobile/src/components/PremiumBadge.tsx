import { View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTheme } from '../theme';
import { useTranslation } from '../i18n';

/** Small star shown next to a premium member's name (cosmetic only). */
export function PremiumBadge({ size = 14 }: { size?: number }) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  return (
    <View
      accessible
      accessibilityLabel={t('premium.badgeLabel')}
      style={{
        width: size + 6,
        height: size + 6,
        borderRadius: (size + 6) / 2,
        backgroundColor: colors.gold,
        alignItems: 'center',
        justifyContent: 'center',
      }}
    >
      <Ionicons name="star" size={size - 2} color="#FFFFFF" />
    </View>
  );
}
