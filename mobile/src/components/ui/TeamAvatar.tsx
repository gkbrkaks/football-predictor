import { useState } from 'react';
import { Image, StyleSheet, Text, View } from 'react-native';
import { colorFor, initials } from '../../utils/format';

/** Team / league crest: logo when available, otherwise colored initials. */
export function TeamAvatar({ name, logo, size = 28 }: { name: string; logo?: string | null; size?: number }) {
  const [failed, setFailed] = useState(false);
  if (logo && !failed) {
    return (
      <Image
        source={{ uri: logo }}
        style={{ width: size, height: size }}
        resizeMode="contain"
        onError={() => setFailed(true)}
      />
    );
  }
  return (
    <View
      style={[
        styles.circle,
        { width: size, height: size, borderRadius: size / 2, backgroundColor: colorFor(name) },
      ]}
    >
      <Text style={[styles.text, { fontSize: Math.max(9, size * 0.36) }]}>{initials(name)}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  circle: { alignItems: 'center', justifyContent: 'center' },
  text: { color: '#FFFFFF', fontWeight: '800', letterSpacing: 0.3 },
});
