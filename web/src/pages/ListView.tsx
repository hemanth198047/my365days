import { useState } from 'react';
import { Link } from 'react-router-dom';
import { hm, nice } from '../ui';

/** Every block in the range as a table that can be filtered. */
export default function ListView({ days }: { days: any[] }) {
  const [category, setCategory] = useState('');
  const [status, setStatus] = useState('');
  const rows = days.flatMap((d) => d.blocks.map((b: any) => ({ ...b, day: d.day })));
  const shown = rows.filter((b) => (!category || b.category === category) && (!status || (b.status ?? 'NONE') === status));
  const categories = [...new Set(rows.map((b) => b.category))].sort();
  return (
    <>
      <div className="row">
        <select aria-label="Category" value={category} onChange={(e) => setCategory(e.target.value)}><option value="">All categories</option>{categories.map((c) => <option key={c}>{c}</option>)}</select>
        <select aria-label="Status" value={status} onChange={(e) => setStatus(e.target.value)}><option value="">Any status</option>
          {['NONE', 'IN_PROGRESS', 'COMPLETE', 'PARTIAL', 'SKIPPED', 'RESCHEDULED'].map((s) => <option key={s} value={s}>{s === 'NONE' ? 'Not recorded' : nice(s)}</option>)}</select>
        <span className="muted">{shown.length} blocks</span>
      </div>
      <div style={{ overflowX: 'auto' }}><table><thead><tr><th>Date</th><th>Time</th><th>Activity</th><th>Category</th><th>Status</th></tr></thead>
        <tbody>{shown.slice(0, 500).map((b) => <tr key={b.day + b.id}><td><Link to={`/plan?day=${b.day}`}>{b.day}</Link></td>
          <td>{hm(b.startMin)}–{hm(b.endMin)}</td><td>{b.activity}</td><td>{b.category}</td><td>{b.status ? nice(b.status) : ''}</td></tr>)}</tbody></table></div>
    </>
  );
}
