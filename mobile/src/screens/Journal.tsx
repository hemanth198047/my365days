import { useState } from 'react';
import { View } from 'react-native';
import { Chips, choices, Form } from '../form';
import { Button, Card, Line, Screen, styles, today, useData } from '../ui';
import { addDays } from './Schedule';

/** The day's priorities and what actually happened. An empty field stays unreported. */
export function DailyLog() {
  const day = today();
  const q = useData<any>(`/daily/${day}`);
  const [saved, setSaved] = useState(false);
  return (
    <Screen title="Daily log" note={q.note} busy={q.busy} onRefresh={q.reload}>
      {q.data && <Form key={day} submit="Save" initial={q.data} fields={[
        { name: 'primaryPriority', label: 'Main priority', kind: 'long' }, { name: 'sideAction', label: 'Side project action', kind: 'long' },
        { name: 'familyFocus', label: 'Family focus', kind: 'long' }, { name: 'status', label: 'How the day went', kind: 'choice', options: choices('COMPLETE', 'PARTIAL', 'SKIPPED', 'REST') },
        { name: 'sleepHours', label: 'Sleep hours', kind: 'number' }, { name: 'movementMin', label: 'Movement minutes', kind: 'number' },
        { name: 'notes', label: 'Notes', kind: 'long' }, { name: 'reflection', label: 'Reflection', kind: 'long' }]}
        onSubmit={(v) => {
          // Fields this screen does not show are sent back unchanged.
          const { day: _d, money: _m, tracks: _t, ...rest } = q.data;
          const cleared = { primaryPriority: null, sideAction: null, familyFocus: null, status: null, sleepHours: null, movementMin: null, notes: null, reflection: null };
          q.act(`/daily/${day}`, 'PUT', { ...rest, ...cleared, ...v });
          setSaved(true);
        }} />}
      {saved && !q.note && <Line muted>Saved.</Line>}
    </Screen>
  );
}

export function Reviews() {
  const [period, setPeriod] = useState('WEEK');
  const d = new Date();
  const now = today();
  const start = period === 'DAY' ? now : period === 'WEEK' ? addDays(now, -((d.getDay() + 6) % 7)) : `${now.slice(0, 7)}-01`;
  const end = period === 'DAY' ? now : period === 'WEEK' ? addDays(start, 6)
    : addDays(`${d.getMonth() === 11 ? d.getFullYear() + 1 : d.getFullYear()}-${String((d.getMonth() + 1) % 12 + 1).padStart(2, '0')}-01`, -1);
  return (
    <Screen title="Reviews">
      <Chips options={choices('DAY', 'WEEK', 'MONTH')} value={period} onChange={setPeriod} />
      <Review key={period} period={period} start={start} end={end} />
    </Screen>
  );
}

function Review({ period, start, end }: { period: string; start: string; end: string }) {
  const q = useData<any>(`/reviews?period=${period}&start=${start}&end=${end}`);
  const [saved, setSaved] = useState(false);
  const names = ['wentWell', 'wentBadly', 'blockers', 'learned', 'changeNext', 'nextAction'] as const;
  const labels = ['What went well', 'What did not', 'What got in the way', 'What I learned', 'What to change', 'Next action'];
  return (
    <>
      {!!q.note && <Line muted>{q.note}</Line>}
      {q.data && <Card>{q.data.evidence.map((e: string) => <Line muted key={e}>{e}</Line>)}</Card>}
      {q.data && <Form submit="Save review" initial={q.data.review ?? {}} fields={names.map((name, i) => ({ name, label: labels[i], kind: 'long' as const }))}
        onSubmit={(v) => {
          const old = q.data.review ?? {};
          const empty = Object.fromEntries(names.map((n) => [n, null]));
          q.act('/reviews', 'PUT', { period, startDate: start, endDate: end, stopDoing: old.stopDoing, continueDoing: old.continueDoing, summary: old.summary, approved: !!old.approved, ...empty, ...v });
          setSaved(true);
        }} />}
      {saved && !q.note && <Line muted>Saved.</Line>}
    </>
  );
}

function CashFlow({ year }: { year: number }) {
  const q = useData<any>(`/finance/cashflow?year=${year}`);
  const used = (q.data?.months ?? []).filter((m: any) => Number(m.revenue) || Number(m.expense) || Number(m.tax));
  if (!used.length) return null;
  return (
    <Card>
      <Line>Cash flow</Line>
      {used.map((m: any) => <Line muted key={m.month}>{new Date(year, m.month - 1, 1).toLocaleDateString(undefined, { month: 'short' })}: in {m.revenue}, out {m.expense}, cash so far {m.cumulativeCash}</Line>)}
    </Card>
  );
}

export function Money() {
  const year = new Date().getFullYear();
  const q = useData<any[]>(`/finance/entries?year=${year}`);
  const total = (type: string) => (q.data ?? []).filter((e) => e.type === type).reduce((sum, e) => sum + Number(e.amount), 0).toFixed(2);
  return (
    <Screen title="Money" note={q.note} busy={q.busy} onRefresh={q.reload}>
      {q.data && <Card><Line>{year}</Line><Line muted>Revenue {total('REVENUE')} · Expenses {total('EXPENSE')} · Tax {total('TAX')}</Line></Card>}
      <CashFlow year={year} />
      <Form submit="Add entry" fields={[
        { name: 'day', label: 'Date (empty means today)', kind: 'date' }, { name: 'stream', label: 'Stream', kind: 'text', required: true },
        { name: 'type', label: 'Type', kind: 'choice', required: true, options: choices('REVENUE', 'EXPENSE', 'TAX') },
        { name: 'amount', label: 'Amount', kind: 'number', required: true }, { name: 'note', label: 'Note', kind: 'text' }]}
        onSubmit={(v) => q.act('/finance/entries', 'POST', { day: today(), ...v })} />
      {q.data?.slice(0, 50).map((e) => <Card key={e.id}>
        <Line>{e.stream}: {e.amount}</Line>
        <Line muted>{e.day} · {e.type.toLowerCase()}{e.note ? ` · ${e.note}` : ''}</Line>
      </Card>)}
      <View style={styles.row}><Line muted>Targets and charts are in the web app.</Line></View>
    </Screen>
  );
}
