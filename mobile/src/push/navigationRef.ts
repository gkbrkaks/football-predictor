import { createNavigationContainerRef } from '@react-navigation/native';
import type { RootStackParamList } from '../navigation/types';

/** Lets push notification taps navigate from outside the screens. */
export const navigationRef = createNavigationContainerRef<RootStackParamList>();
