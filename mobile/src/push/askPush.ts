import { Alert } from 'react-native';
import { markAskedAfterCoupon, registerDevice, requestPermission, shouldAskAfterCoupon } from './push';

/**
 * After the first coupon: explain first, then show the system prompt (iOS asks only once,
 * so it is only shown to users who said yes here).
 */
export async function askPushAfterCoupon(t: (key: string) => string): Promise<void> {
  if (!(await shouldAskAfterCoupon())) return;
  await markAskedAfterCoupon();
  Alert.alert(t('push.askTitle'), t('push.askText'), [
    { text: t('push.askNo'), style: 'cancel' },
    {
      text: t('push.askYes'),
      onPress: async () => {
        if ((await requestPermission()) === 'granted') await registerDevice().catch(() => undefined);
      },
    },
  ]);
}
