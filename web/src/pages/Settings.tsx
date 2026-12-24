import NotificationSettings from './NotificationSettings';
import PasswordForm from './PasswordForm';
import Activity from './Activity';
import { useState } from 'react';
import { api, download, setTokens, signOut } from '../api';
import { Err, Field, formData, hm, nice, Page, State, toMin, useGet, useSave } from '../ui';

const STYLES = ['Friendly companion', 'Professional mentor', 'Student study partner', 'Business coach', 'Calm productivity guide', 'Direct accountability partner'];
const AREAS: [string, string][] = [['student', 'Study'], ['work', 'Work'], ['business', 'Business'], ['learning', 'Learning'], ['wellness', 'Wellness'], ['family', 'Family'], ['money', 'Money']];
const ROLES = ['WORKING_PROFESSIONAL', 'SENIOR_EXECUTIVE', 'SOFTWARE_ENGINEER', 'ENTREPRENEUR', 'RETAIL_OWNER', 'FREELANCER',
  'HOMEMAKER', 'SCHOOL_STUDENT', 'CLASS_6_STUDENT', 'CLASS_12_STUDENT', 'COLLEGE_STUDENT', 'EXAM_ASPIRANT', 'TEACHER', 'RETIRED', 'CUSTOM'];

function DataAndReminders() {
  const reminders = useGet('/reminders');
  const save = useSave((v: any) => api('/reminders/settings', 'PUT', v));
  const exportData = useSave(() => download('/account/export', 'my365days-data.json'));
  const erase = useSave(async (password: string) => { await api('/account/delete', 'POST', { password }); setTokens(null); });
  const s = reminders.data?.settings;
  return (
    <>
      <h2>Reminders</h2>
      {s && <form className="panel grid" onSubmit={(e) => {
        const f = formData(e);
        if ('Notification' in window && Notification.permission === 'default') void Notification.requestPermission();
        save.mutate({ enabled: !!f.enabled, quietStartMin: toMin(f.quietStart), quietEndMin: toMin(f.quietEnd), maxPerDay: Number(f.maxPerDay) });
      }}>
        <label className="row"><input type="checkbox" name="enabled" defaultChecked={s.enabled} /> Reminders on</label>
        <Field label="Quiet from"><input name="quietStart" type="time" required defaultValue={hm(s.quietStartMin)} /></Field>
        <Field label="Quiet until"><input name="quietEnd" type="time" required defaultValue={hm(s.quietEndMin)} /></Field>
        <Field label="Notifications a day, at most"><input name="maxPerDay" type="number" min={0} max={50} required defaultValue={s.maxPerDay} /></Field>
        <button>Save reminders</button><Err e={save.error} />
      </form>}
      <h2>Your data</h2>
      <div className="panel">
        <button onClick={() => exportData.mutate()}>Download all my data</button>
        <form className="row" style={{ marginTop: '1rem' }} onSubmit={(e) => {
          const f = formData(e);
          if (confirm('Permanently delete your account and all its data? This cannot be undone.')) erase.mutate(f.password);
        }}>
          <input name="password" type="password" required autoComplete="current-password" placeholder="Password" aria-label="Password to delete account" />
          <button className="danger">Delete my account</button>
        </form>
        <Err e={erase.error || exportData.error} />
      </div>
    </>
  );
}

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
          saveProfile.mutate({ areas: new FormData(e.currentTarget).getAll('area').join(','), name: f.name, roleType: f.roleType, primary: !!f.primary, coachingStyle: f.coachingStyle || null,
            sleepStartMin: toMin(f.sleepStart), sleepEndMin: toMin(f.sleepEnd), sleepTargetHours: Number(f.sleepTargetHours), id: p.id });
        }}>
          <Field label={p.id ? 'Profile' : 'New profile'}><input name="name" required defaultValue={p.name} /></Field>
          <Field label="Role"><select name="roleType" defaultValue={p.roleType}>{ROLES.map((r) => <option key={r} value={r}>{nice(r)}</option>)}</select></Field>
          <Field label="Sleep from"><input name="sleepStart" type="time" required defaultValue={hm(p.sleepStartMin)} /></Field>
          <Field label="Wake at"><input name="sleepEnd" type="time" required defaultValue={hm(p.sleepEndMin)} /></Field>
          <Field label="Sleep target (hours)"><input name="sleepTargetHours" type="number" step="0.5" min={4} max={14} defaultValue={p.sleepTargetHours} /></Field>
          <Field label="Coaching style"><select name="coachingStyle" defaultValue={p.coachingStyle ?? ''}><option value="">Use the general setting</option>
            {[...new Set([...STYLES, p.coachingStyle].filter(Boolean))].map((x) => <option key={x}>{x}</option>)}</select></Field>
          {p.id && p.isPrimary && <div className="row" style={{ gridColumn: '1 / -1' }}><span className="muted">Show in the menu:</span>{AREAS.map(([id, label]) =>
            <label key={id} className="row"><input type="checkbox" name="area" value={id} defaultChecked={!p.areas || p.areas.split(',').includes(id)} />{label}</label>)}</div>}
          <label className="row"><input type="checkbox" name="primary" defaultChecked={p.isPrimary} /> Primary</label>
          <div className="row"><button>{p.id ? 'Save' : 'Add profile'}</button>
            {p.id && !p.isPrimary && <button type="button" className="link danger" onClick={() => remove.mutate(p.id)}>Delete</button>}</div>
        </form>
      ))}
      <NotificationSettings />
      <PasswordForm />
      <Activity />
      <DataAndReminders />
    </Page>
  );
}
