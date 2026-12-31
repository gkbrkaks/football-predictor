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
    // React Native Firebase (27+, Firebase via Swift Package Manager) needs dynamic frameworks on
    // iOS: with static linkage each Firebase pod embeds its own SDK copy and pod install refuses.
    ['expo-build-properties', { ios: { useFrameworks: 'dynamic' } }],
  ];
  if (hasIos || hasAndroid) plugins.push('@react-native-firebase/app');
  // "Google ile devam et" on iOS needs the reversed iOS client ID as URL scheme (Android needs nothing here).
  const googleIosScheme = process.env.GOOGLE_IOS_URL_SCHEME;
  if (googleIosScheme) plugins.push(['@react-native-google-signin/google-signin', { iosUrlScheme: googleIosScheme }]);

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
