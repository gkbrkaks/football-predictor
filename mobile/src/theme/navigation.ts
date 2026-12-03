import { Platform } from 'react-native';
import type { Theme } from '@react-navigation/native';
import type { BottomTabNavigationOptions } from '@react-navigation/bottom-tabs';
import type { NativeStackNavigationOptions } from '@react-navigation/native-stack';
import { type ColorPalette, darkColors, lightColors } from './colors';

export function getNavigationTheme(isDark: boolean): Theme {
  const c = isDark ? darkColors : lightColors;
  return {
    dark: isDark,
    colors: {
      primary: c.primary,
      background: c.background,
      card: c.surface,
      text: c.text,
      border: c.border,
      notification: c.danger,
    },
    fonts: {
      regular: { fontFamily: 'System', fontWeight: '400' },
      medium: { fontFamily: 'System', fontWeight: '500' },
      bold: { fontFamily: 'System', fontWeight: '700' },
      heavy: { fontFamily: 'System', fontWeight: '800' },
    },
  };
}

export function getScreenOptions(
  colors: ColorPalette,
  backTitle = 'Geri'
): NativeStackNavigationOptions {
  return {
    headerStyle: { backgroundColor: colors.surface },
    headerTintColor: colors.primary,
    headerTitleStyle: { fontWeight: '800', fontSize: 18, color: colors.text },
    headerShadowVisible: false,
    headerBackTitle: backTitle,
    headerBackButtonDisplayMode: 'default',
    animation: 'slide_from_right',
    animationDuration: 280,
    gestureEnabled: true,
    contentStyle: { backgroundColor: colors.background },
  };
}

export function getTabBarOptions(
  colors: ColorPalette,
  bottomInset: number
): BottomTabNavigationOptions {
  const isWeb = Platform.OS === 'web';
  const bottomPad = bottomInset > 0 ? bottomInset : Platform.OS === 'ios' ? 24 : 10;
  // Native: the layout that is known to render correctly on iOS/Android. Do not add flex /
  // justify tweaks to the item, icon or label here: they clip the icons on devices.
  // Android: a little taller (Roboto labels sit lower than on iOS), so the label never reaches
  // the system navigation buttons below the bar
  const tabBarHeight = (isWeb ? 62 : Platform.OS === 'android' ? 58 : 50) + bottomPad;

  return {
    headerStyle: { backgroundColor: colors.surface },
    headerShadowVisible: false,
    headerTitleStyle: { fontWeight: '800', fontSize: 18, color: colors.text },
    tabBarActiveTintColor: colors.primary,
    tabBarInactiveTintColor: colors.textLight,
    tabBarHideOnKeyboard: true,
    // tab labels keep their size under large system font settings, otherwise they overflow the bar
    tabBarAllowFontScaling: false,
    tabBarStyle: {
      backgroundColor: colors.tabBar,
      borderTopColor: colors.tabBarBorder,
      borderTopWidth: 1,
      paddingTop: 4,
      paddingBottom: bottomPad,
      height: tabBarHeight,
    },
    tabBarLabelStyle: isWeb
      ? // react-native-web lets the label shrink to a few px inside the item; keep its height
        { fontSize: 10, lineHeight: 13, fontWeight: '700', marginTop: 3, flexShrink: 0 }
      : { fontSize: 10, fontWeight: '600', marginTop: 1, marginBottom: 2 },
    tabBarIconStyle: {
      marginTop: 2,
    },
    tabBarItemStyle: {
      paddingVertical: 0,
    },
  };
}

/** @deprecated */
export const navigationTheme = getNavigationTheme(false);
/** @deprecated */
export const screenOptions = getScreenOptions(lightColors);
/** @deprecated */
export const tabBarOptions = {};
