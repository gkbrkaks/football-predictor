// Firebase push setup on top of app.json. The Firebase files are optional: without them the app
// builds and runs as before, only phone push notifications are off (see README → Push bildirimleri).
const fs = require('fs');
const path = require('path');

const IOS_FILE = process.env.GOOGLE_SERVICES_PLIST || './firebase/GoogleService-Info.plist';
const ANDROID_FILE = process.env.GOOGLE_SERVICES_JSON || './firebase/google-services.json';
const exists = (file) => fs.existsSync(path.resolve(__dirname, file));

module.exports = ({ config }) => {
  const hasIos = exists(IOS_FILE);
  const hasAndroid = exists(ANDROID_FILE);
  const plugins = [
    ...(config.plugins ?? []),
    // React Native Firebase needs static frameworks on iOS (always, since its pods are autolinked)
    // Android: Kotlin 1.9.25 keeps expo-modules-core's Compose compiler (1.5.15) and the Kotlin
    // Gradle plugin on the same version; otherwise :expo-modules-core:compileDebugKotlin fails.
    ['expo-build-properties', { ios: { useFrameworks: 'static' }, android: { kotlinVersion: '1.9.25' } }],
  ];
  if (hasIos || hasAndroid) plugins.push('@react-native-firebase/app');

  return {
    ...config,
    plugins,
    ios: {
      ...config.ios,
      ...(hasIos && {
        googleServicesFile: IOS_FILE,
        entitlements: { ...(config.ios?.entitlements ?? {}), 'aps-environment': 'development' },
        infoPlist: {
          ...(config.ios?.infoPlist ?? {}),
          UIBackgroundModes: ['remote-notification'],
        },
      }),
    },
    android: {
      ...config.android,
      ...(hasAndroid && { googleServicesFile: ANDROID_FILE }),
      permissions: [...new Set([...(config.android?.permissions ?? []), 'android.permission.POST_NOTIFICATIONS'])],
    },
  };
};
