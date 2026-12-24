import { Err, useGet } from '../ui';

const WORDS: [RegExp, string][] = [
  [/export/, 'Data exported'], [/account/, 'Account change'], [/auth\/password/, 'Password changed'], [/auth\/me/, 'Account details changed'],
  [/connections/, 'Connection changed'], [/billing/, 'Payment started'], [/family/, 'Family space changed'], [/ai\/settings/, 'AI settings changed'],
  [/calendar/, 'Calendar sharing or import'], [/templates/, 'Shared template'], [/notifications/, 'Notification settings'], [/workbook/, 'Workbook import'],
];
const words = (action: string) => (action.startsWith('/') || action.includes(' /') ? WORDS.find(([r]) => r.test(action))?.[1] ?? action : action);

/** Recent sign-ins and sensitive actions, so unfamiliar ones can be noticed. */
export default function Activity() {
  const q = useGet<any[]>('/account/activity');
  return (
    <details className="panel">
      <summary>Recent account activity</summary>
      <ul className="list">{q.data?.map((a, i) => (
        <li key={i} className="row"><span style={{ flex: 1 }}>{words(a.action)}{a.status >= 400 && a.action.includes('/') ? ' (not completed)' : ''}</span>
          <span className="muted">{a.ip}</span><span className="muted">{new Date(a.at).toLocaleString()}</span></li>
      ))}</ul>
      <Err e={q.error} />
    </details>
  );
}
