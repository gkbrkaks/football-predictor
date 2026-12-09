import { Alert, Platform, Share } from 'react-native';

/**
 * Shares a text: the system share sheet on phones; in the browser the Web Share API when there is
 * one (mobile browsers), otherwise the text is copied to the clipboard.
 */
export async function shareText(message: string, title: string | undefined, copiedMessage: string): Promise<void> {
  try {
    if (Platform.OS === 'web') {
      const nav = typeof navigator !== 'undefined' ? navigator : undefined;
      if (nav?.share) {
        await nav.share({ text: message, title });
        return;
      }
      await nav?.clipboard?.writeText(message);
      Alert.alert(copiedMessage);
      return;
    }
    await Share.share({ message, title });
  } catch {
    // share sheet dismissed / not available
  }
}
