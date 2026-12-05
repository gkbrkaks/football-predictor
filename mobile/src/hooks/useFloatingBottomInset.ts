import { useContext } from 'react';
import { BottomTabBarHeightContext } from '@react-navigation/bottom-tabs';
import { useSafeAreaInsets } from 'react-native-safe-area-context';

/**
 * Bottom space a view pinned to the screen bottom must keep free. Inside the tab navigator the tab bar
 * already sits above the system navigation, so nothing is needed; on stack screens without a tab bar
 * (e.g. "Kupon yap" from a league) Android draws edge-to-edge and the gesture bar / navigation buttons
 * would cover the view.
 */
export function useFloatingBottomInset(): number {
  const tabBarHeight = useContext(BottomTabBarHeightContext);
  const insets = useSafeAreaInsets();
  return tabBarHeight != null ? 0 : insets.bottom;
}
