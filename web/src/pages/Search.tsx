import { useState } from 'react';
import { formData, nice, Page, State, useGet } from '../ui';

export default function Search() {
  const [term, setTerm] = useState('');
  const q = useGet<any[]>(`/search?q=${encodeURIComponent(term)}`, term.length >= 2);
  return (
    <Page title="Search">
      <form className="row" onSubmit={(e) => setTerm((formData(e).q ?? '').trim())}>
        <input name="q" minLength={2} maxLength={80} required aria-label="Search for" placeholder="Goals, tasks, schedule, records" />
        <button className="primary">Search</button>
      </form>
      {term && <State q={q} empty="Nothing found." />}
      <ul className="list">{q.data?.map((r, i) => <li key={i}><span className="tag">{nice(r.kind.toUpperCase())}</span> {r.title} <span className="muted">{r.day}</span></li>)}</ul>
    </Page>
  );
}
