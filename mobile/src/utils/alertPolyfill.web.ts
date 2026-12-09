import { Alert, type AlertButton } from 'react-native';

/**
 * react-native-web's Alert.alert does nothing, so confirmations (delete account, leave league...)
 * would silently fail in the browser. Map them to the browser's own dialogs:
 * one button (or none) -> alert(), a cancel button plus one action -> confirm().
 */
Alert.alert = (title: string, message?: string, buttons?: AlertButton[]) => {
  const text = [title, message].filter(Boolean).join('\n\n');
  const list = buttons ?? [];
  const cancel = list.find((b) => b.style === 'cancel');
  const actions = list.filter((b) => b !== cancel);
  if (actions.length === 0 || (actions.length === 1 && !cancel && list.length === 1)) {
    window.alert(text);
    (actions[0] ?? cancel)?.onPress?.();
    return;
  }
  const action = actions[actions.length - 1];
  if (window.confirm(text)) {
    action.onPress?.();
  } else {
    (cancel ?? (actions.length > 1 ? actions[0] : undefined))?.onPress?.();
  }
};
