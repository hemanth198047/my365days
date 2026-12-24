import { useState } from 'react';
import { api, signOut } from '../api';
import { Err, Field, formData, hm, nice, Page, State, toMin, useGet, useSave } from '../ui';

const ROLES = ['WORKING_PROFESSIONAL', 'SENIOR_EXECUTIVE', 'SOFTWARE_ENGINEER', 'ENTREPRENEUR', 'RETAIL_OWNER', 'FREELANCER',
  'HOMEMAKER', 'SCHOOL_STUDENT', 'CLASS_6_STUDENT', 'CLASS_12_STUDENT', 'COLLEGE_STUDENT', 'EXAM_ASPIRANT', 'TEACHER', 'RETIRED', 'CUSTOM'];

export default function Settings() {
  const me = useGet('/auth/me');
  const profiles = useGet<any[]>('/profiles');
  const [theme, setTheme] = useState(document.documentElement.dataset.theme);
  const account = useSave((a: any) => api('/auth/me', 'PUT', a));
  const saveProfile = useSave((p: any) => api(p.id ? `/profiles/${p.id}` : '/profiles', p.id ? 'PUT' : 'POST', p));
  const remove = useSave((id: string) => api(`/profiles/${id}`, 'DELETE'));
  const flip = () => {
    const next = theme === 'dark' ? 'light' : 'dark';
    document.documentElement.dataset.theme = next;
    try { localStorage.setItem('my365.theme', next); } catch { /* preference only */ }
    setTheme(next);
  };
  return (
    <Page title="Settings" actions={<><button onClick={flip}>{theme === 'dark' ? 'Light' : 'Dark'} mode</button><button onClick={signOut}>Sign out</button></>}>
      <State q={me} />
      {me.data && (
        <form className="panel grid" onSubmit={(e) => account.mutate(formData(e))}>
          <Field label="Name"><input name="displayName" required defaultValue={me.data.displayName} /></Field>
          <Field label="Time zone"><input name="timezone" required defaultValue={me.data.timezone} /></Field>
          <Field label="Currency"><input name="currency" required maxLength={3} defaultValue={me.data.currency} /></Field>
          <button className="primary">Save account</button>
          <Err e={account.error} />
        </form>
      )}
      <h2>Roles</h2>
      <p className="muted">Add one profile for each role you hold.</p>
      <Err e={saveProfile.error || remove.error} />
      {[...(profiles.data ?? []), { roleType: 'CUSTOM', sleepStartMin: 1320, sleepEndMin: 360, sleepTargetHours: 7 }].map((p: any) => (
        <form key={p.id ?? `new-${profiles.data?.length}`} className="panel grid" onSubmit={(e) => {
          const f = formData(e);
          saveProfile.mutate({ name: f.name, roleType: f.roleType, primary: !!f.primary, coachingStyle: f.coachingStyle,
            sleepStartMin: toMin(f.sleepStart), sleepEndMin: toMin(f.sleepEnd), sleepTargetHours: Number(f.sleepTargetHours), id: p.id });
        }}>
          <Field label={p.id ? 'Profile' : 'New profile'}><input name="name" required defaultValue={p.name} /></Field>
          <Field label="Role"><select name="roleType" defaultValue={p.roleType}>{ROLES.map((r) => <option key={r} value={r}>{nice(r)}</option>)}</select></Field>
          <Field label="Sleep from"><input name="sleepStart" type="time" required defaultValue={hm(p.sleepStartMin)} /></Field>
          <Field label="Wake at"><input name="sleepEnd" type="time" required defaultValue={hm(p.sleepEndMin)} /></Field>
          <Field label="Sleep target (hours)"><input name="sleepTargetHours" type="number" step="0.5" min={4} max={14} defaultValue={p.sleepTargetHours} /></Field>
          <Field label="Coaching style"><input name="coachingStyle" defaultValue={p.coachingStyle ?? ''} /></Field>
          <label className="row"><input type="checkbox" name="primary" defaultChecked={p.isPrimary} /> Primary</label>
          <div className="row"><button>{p.id ? 'Save' : 'Add profile'}</button>
            {p.id && !p.isPrimary && <button type="button" className="link danger" onClick={() => remove.mutate(p.id)}>Delete</button>}</div>
        </form>
      ))}
    </Page>
  );
}
