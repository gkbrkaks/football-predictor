import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import type { Match, PredictionPick } from '../types';

interface Props {
  match: Match;
  selectedPick?: PredictionPick | null;
  onPick: (pick: PredictionPick) => void;
  onPress?: () => void;
}

export function MatchCard({ match, selectedPick, onPick, onPress }: Props) {
  const locked = match.predictionLocked || (match.submitted && !selectedPick);
  const activePick = selectedPick ?? match.userPick;

  return (
    <TouchableOpacity
      style={[styles.card, match.submitted && styles.submitted]}
      onPress={onPress}
      activeOpacity={onPress ? 0.7 : 1}
      disabled={!onPress}
    >
      <Text style={styles.teams}>{match.homeTeam} vs {match.awayTeam}</Text>
      <Text style={styles.meta}>
        {new Date(match.kickoffAt).toLocaleString()} · {match.status}
        {match.submitted ? ' · Oynandı ✓' : ''}
      </Text>
      <View style={styles.row}>
        {(['H', 'D', 'A'] as PredictionPick[]).map((pick) => (
          <TouchableOpacity
            key={pick}
            style={[styles.btn, activePick === pick && styles.selected, locked && styles.disabled]}
            disabled={locked}
            onPress={() => onPick(pick)}
          >
            <Text style={activePick === pick ? styles.selectedText : undefined}>
              {pick === 'H' ? '1' : pick === 'D' ? 'X' : '2'}
            </Text>
          </TouchableOpacity>
        ))}
      </View>
      {onPress && <Text style={styles.detailHint}>Detay & tam skor ›</Text>}
    </TouchableOpacity>
  );
}

const styles = StyleSheet.create({
  card: { padding: 16, marginBottom: 12, backgroundColor: '#f5f5f5', borderRadius: 8 },
  submitted: { borderWidth: 1, borderColor: '#4caf50' },
  teams: { fontSize: 16, fontWeight: '600' },
  meta: { color: '#666', marginVertical: 4 },
  row: { flexDirection: 'row', gap: 8, marginTop: 8 },
  btn: { flex: 1, padding: 12, alignItems: 'center', backgroundColor: '#fff', borderRadius: 6 },
  selected: { backgroundColor: '#1a472a' },
  selectedText: { color: '#fff', fontWeight: '700' },
  disabled: { opacity: 0.5 },
  detailHint: { fontSize: 11, color: '#1a472a', marginTop: 8, fontWeight: '600' },
});
