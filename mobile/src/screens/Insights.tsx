import { View } from 'react-native';
import { Card, colors, Line, Screen, today, useData } from '../ui';
import { addDays } from './Schedule';

function Bars({ title, rows, unit }: { title: string; rows: [string, number][]; unit: string }) {
  const max = Math.max(1, ...rows.map((r) => r[1]));
  return (
    <Card>
      <Line>{title}</Line>
      {rows.every((r) => !r[1]) ? <Line muted>Nothing recorded yet.</Line> : rows.map(([label, value]) => <View key={label} accessible accessibilityLabel={`${label}: ${value}${unit}`}>
        <Line muted>{label} · {value}{unit}</Line>
        <View style={{ height: 8, borderRadius: 4, backgroundColor: colors.main, width: `${(100 * value) / max}%` }} />
      </View>)}
    </Card>
  );
}

export default function Insights() {
  const to = today();
  const q = useData<any>(`/analytics/trends?from=${addDays(to, -55)}&to=${to}`);
  const weeks = (key: string, scale = 1): [string, number][] => (q.data?.weeks ?? []).map((w: any) => [w.week, Math.round((w[key] ?? 0) / scale * 10) / 10]);
  return (
    <Screen title="Insights" note={q.note} busy={q.busy} onRefresh={q.reload}>
      {q.data && <>
        <Card><Line>Goals</Line><Line muted>{q.data.goals.open} open · {q.data.goals.achieved} achieved · {q.data.goals.progress ?? 0}% average</Line></Card>
        <Bars title="Plan completed, by week" rows={weeks('execution')} unit="%" />
        <Bars title="Focus hours, by week" rows={weeks('focusMin', 60)} unit=" h" />
        <Bars title="Sleep hours, by week" rows={weeks('sleep')} unit=" h" />
        <Card><Line>Due in the next 30 days</Line>{q.data.deadlines.length === 0 ? <Line muted>Nothing is due.</Line>
          : q.data.deadlines.map((d: any, i: number) => <Line muted key={i}>{d.day} · {d.title}</Line>)}</Card>
      </>}
    </Screen>
  );
}
