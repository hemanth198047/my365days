import { useState } from 'react';
import { Link } from 'react-router-dom';
import { hm, iso, nice, Page, State, useGet } from '../ui';

const STUDENT = ['SCHOOL_STUDENT', 'CLASS_6_STUDENT', 'CLASS_12_STUDENT', 'COLLEGE_STUDENT', 'EXAM_ASPIRANT'];
const BUSINESS = ['ENTREPRENEUR', 'RETAIL_OWNER', 'FREELANCER'];
const JOB = ['WORKING_PROFESSIONAL', 'SENIOR_EXECUTIVE', 'SOFTWARE_ENGINEER', 'TEACHER'];

/** What a dashboard shows for each kind of role: [module area, its page, title]. */
const areas = (role: string): [string, string, string][] => [
  ...(STUDENT.includes(role) ? [['student', '/student', 'Study'] as [string, string, string]] : []),
  ...(JOB.includes(role) ? [['work', '/work', 'Work'] as [string, string, string]] : []),
  ...(BUSINESS.includes(role) ? [['business', '/business', 'Business'] as [string, string, string]] : []),
  ['learning', '/learning', 'Learning'],
  ['wellness', '/wellness', 'Wellness'],
];

function Area({ area, path, title }: { area: string; path: string; title: string }) {
  const q = useGet<string[]>(`/modules/insights/${area}`);
  return (
    <section className="panel">
      <h2 style={{ marginTop: 0 }}>{title}</h2>
      <State q={q} />
      {q.data && (q.data.length ? <ul>{q.data.map((x) => <li key={x}>{x}</li>)}</ul> : <p className="muted">Nothing recorded yet.</p>)}
      <Link to={path}>Open {title.toLowerCase()}</Link>
    </section>
  );
}

function Advice({ id }: { id: string }) {
  const q = useGet<string[]>(`/profiles/${id}/advice`);
  return q.data?.length ? <section className="panel"><h2 style={{ marginTop: 0 }}>Worth doing next</h2><ul>{q.data.map((x) => <li key={x}>{x}</li>)}</ul></section> : null;
}

export default function Roles() {
  const profiles = useGet<any[]>('/profiles');
  const [picked, setPicked] = useState<string>();
  const day = iso(new Date());
  const goals = useGet<any[]>('/goals');
  const today = useGet(`/days/${day}`);
  const p = profiles.data?.find((x) => x.id === picked) ?? profiles.data?.find((x) => x.isPrimary) ?? profiles.data?.[0];
  const active = goals.data?.filter((g) => g.status === 'IN_PROGRESS' || g.status === 'NOT_STARTED').slice(0, 6) ?? [];
  return (
    <Page title="My roles" actions={profiles.data?.map((x) => (
      <button key={x.id} className={x.id === p?.id ? 'primary' : ''} aria-pressed={x.id === p?.id} onClick={() => setPicked(x.id)}>{x.name}</button>))}>
      <State q={profiles} empty="Add a role under Settings to see its dashboard." />
      {p && <>
        <p className="muted">{nice(p.roleType)}{p.roleType === 'RETIRED' || p.roleType === 'HOMEMAKER' ? ' · family and money have their own pages' : ''}</p>
        <Advice id={p.id} />
        <div className="grid" style={{ alignItems: 'start' }}>
          {areas(p.roleType).map(([a, path, title]) => <Area key={a} area={a} path={path} title={title} />)}
          <section className="panel">
            <h2 style={{ marginTop: 0 }}>Goals</h2>
            {active.length ? <ul>{active.map((g) => <li key={g.id}>{g.title} <span className="muted">{g.progress}%</span></li>)}</ul> : <p className="muted">No open goals.</p>}
            <Link to="/goals">All goals</Link>
          </section>
          <section className="panel">
            <h2 style={{ marginTop: 0 }}>Today</h2>
            {today.data && !today.data.blocks.length && <p className="muted">Nothing scheduled.</p>}
            <ul>{today.data?.blocks.filter((b: any) => !b.category.toLowerCase().startsWith('sleep')).slice(0, 6)
              .map((b: any) => <li key={b.startMin}>{hm(b.startMin)} {b.activity}</li>)}</ul>
            <Link to="/today">Open today</Link>
          </section>
        </div>
      </>}
    </Page>
  );
}
