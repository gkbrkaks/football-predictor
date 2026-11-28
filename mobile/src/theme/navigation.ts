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
  // Room for icon (24) + label (14) + padding; the old 50px clipped labels on some devices / web.
  const bottomPad = bottomInset > 0 ? bottomInset : Platform.OS === 'ios' ? 20 : 8;
  const tabBarHeight = 66 + bottomPad;

  return {
    headerStyle: { backgroundColor: colors.surface },
    headerShadowVisible: false,
    headerTitleStyle: { fontWeight: '800', fontSize: 18, color: colors.text },
    tabBarActiveTintColor: colors.primary,
    tabBarInactiveTintColor: colors.textLight,
    tabBarHideOnKeyboard: true,
    tabBarStyle: {
      backgroundColor: colors.tabBar,
      borderTopColor: colors.tabBarBorder,
      borderTopWidth: 1,
      paddingTop: 6,
      paddingBottom: bottomPad,
      height: tabBarHeight,
    },
    tabBarLabelStyle: {
      fontSize: 10,
      lineHeight: 13,
      fontWeight: '700',
      marginTop: 3,
      // never let the label be squeezed by the icon container (it was clipped to ~7px)
      flexShrink: 0,
    },
    tabBarIconStyle: {
      flexGrow: 0,
      flexShrink: 0,
    },
    tabBarItemStyle: {
      paddingVertical: 4,
      justifyContent: 'center',
    },
  };
}

/** @deprecated */
export const navigationTheme = getNavigationTheme(false);
/** @deprecated */
export const screenOptions = getScreenOptions(lightColors);
/** @deprecated */
export const tabBarOptions = {};
