import { Platform, ViewStyle } from 'react-native';

const base = Platform.select({
  ios: {
    shadowColor: '#0D1F17',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.06,
    shadowRadius: 8,
  },
  android: { elevation: 2 },
  default: {},
}) as ViewStyle;

const medium = Platform.select({
  ios: {
    shadowColor: '#0D1F17',
    shadowOffset: { width: 0, height: 4 },
    shadowOpacity: 0.1,
    shadowRadius: 12,
  },
  android: { elevation: 4 },
  default: {},
}) as ViewStyle;

export const shadows = {
  sm: base,
  md: medium,
};
