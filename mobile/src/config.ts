import { Platform } from 'react-native';

// iOS simülatör: localhost
// Android emülatör: 10.0.2.2
// Fiziksel cihaz: Mac IP'nizi yazın, örn. http://192.168.1.10:8080/api
const DEV_API =
  Platform.OS === 'android'
    ? 'http://10.0.2.2:8080/api'
    : 'http://localhost:8080/api';

export const API_BASE = process.env.EXPO_PUBLIC_API_URL ?? DEV_API;
