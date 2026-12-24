import { useState } from 'react';
import { Pressable, Text, TextInput, View } from 'react-native';
import { Button, Card, colors, Line, styles } from './ui';

export interface FieldDef {
  name: string;
  label: string;
  kind: 'text' | 'long' | 'number' | 'date' | 'time' | 'choice' | 'secret' | 'email';
  required?: boolean;
  options?: { value: string; label: string }[];
}
export type Values = Record<string, any>;

export const choices = (...values: string[]) => values.map((v) => ({ value: v, label: v.charAt(0) + v.slice(1).toLowerCase().replace(/_/g, ' ') }));

export function Chips({ options, value, onChange }: { options: { value: string; label: string }[]; value: string; onChange: (v: string) => void }) {
  return (
    <View style={styles.row}>
      {options.map((o) => <Pressable key={o.value} accessibilityRole="radio" accessibilityState={{ selected: o.value === value }} onPress={() => onChange(o.value)}
        style={{ paddingHorizontal: 12, minHeight: 36, justifyContent: 'center', borderRadius: 18, borderWidth: 1, borderColor: o.value === value ? colors.main : '#d1d5db', backgroundColor: o.value === value ? colors.main : 'transparent' }}>
        <Text style={{ color: o.value === value ? '#fff' : colors.text }}>{o.label}</Text>
      </Pressable>)}
    </View>
  );
}

const hints: Partial<Record<FieldDef['kind'], string>> = { date: 'YYYY-MM-DD', time: 'HH:MM' };

/** Dates and times are typed; the server rejects anything it cannot read. Empty fields are left out. */
export function Form({ fields, initial, submit, onSubmit }: { fields: FieldDef[]; initial?: Values; submit: string; onSubmit: (v: Values) => void }) {
  const start = () => Object.fromEntries(fields.map((f) => [f.name, initial?.[f.name] != null ? String(initial[f.name]) : f.kind === 'choice' && f.required ? f.options?.[0]?.value ?? '' : '']));
  const [values, setValues] = useState<Record<string, string>>(start);
  const [problem, setProblem] = useState('');
  const set = (name: string, v: string) => setValues((old) => ({ ...old, [name]: v }));
  const send = () => {
    const missing = fields.find((f) => f.required && !values[f.name]?.trim());
    if (missing) return setProblem(`${missing.label} is needed`);
    const out: Values = {};
    for (const f of fields) {
      const v = f.kind === 'secret' ? values[f.name] : values[f.name]?.trim();
      if (!v) continue;
      if (f.kind === 'number') {
        const n = Number(v);
        if (!Number.isFinite(n)) return setProblem(`${f.label} must be a number`);
        out[f.name] = n;
      } else out[f.name] = v;
    }
    setProblem('');
    onSubmit(out);
    if (!initial) setValues(start());
  };
  return (
    <Card>
      {fields.map((f) => <View key={f.name} style={{ gap: 4 }}>
        <Line muted>{f.label}{f.required ? ' *' : ''}</Line>
        {f.kind === 'choice'
          ? <Chips options={f.required ? f.options! : [{ value: '', label: 'None' }, ...f.options!]} value={values[f.name]} onChange={(v) => set(f.name, v)} />
          : <TextInput style={styles.input} value={values[f.name]} onChangeText={(v) => set(f.name, v)} accessibilityLabel={f.label}
              placeholder={hints[f.kind]} multiline={f.kind === 'long'} secureTextEntry={f.kind === 'secret'}
              autoCapitalize={f.kind === 'email' || f.kind === 'secret' ? 'none' : 'sentences'}
              keyboardType={f.kind === 'number' ? 'decimal-pad' : f.kind === 'email' ? 'email-address' : 'default'} />}
      </View>)}
      {!!problem && <Text style={{ color: colors.danger }}>{problem}</Text>}
      <Button label={submit} onPress={send} />
    </Card>
  );
}
