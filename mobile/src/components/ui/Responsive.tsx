import type { ReactNode } from 'react';
import { View, type ViewStyle } from 'react-native';
import { useResponsive } from '../../hooks/useResponsive';

/** Centers content and caps its width on tablets / web; full width on phones. */
export function ResponsiveContainer({
  children,
  maxWidth,
  style,
}: {
  children: ReactNode;
  maxWidth?: number;
  style?: ViewStyle | ViewStyle[];
}) {
  const { contentMaxWidth } = useResponsive();
  return (
    <View style={[{ width: '100%', maxWidth: maxWidth ?? contentMaxWidth, alignSelf: 'center' }, style]}>
      {children}
    </View>
  );
}
