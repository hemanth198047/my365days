import { useEffect, useState } from 'react';
import { Navigate, NavLink, Route, Routes } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import { signedIn } from './api';
import Auth from './pages/Auth';
import { routes } from './routes';
import Reminders from './Reminders';
import Sync from './Sync';
import EmailLink from './pages/EmailLink';
import OAuthReturn from './pages/OAuthReturn';

export default function App() {
  const [authed, setAuthed] = useState(signedIn());
  const client = useQueryClient();
  useEffect(() => {
    const sync = () => { setAuthed(signedIn()); if (!signedIn()) client.clear(); };
    window.addEventListener('auth', sync);
    return () => window.removeEventListener('auth', sync);
  }, [client]);

  if (location.pathname === '/reset' || location.pathname === '/verify') return <EmailLink />;
  if (!authed) return <Auth />;
  return (
    <div className="shell">
      <nav aria-label="Main">
        <strong>My365Days</strong>
        {routes.map((r) => <NavLink key={r.path} to={r.path}>{r.label}</NavLink>)}
      </nav>
      <main>
        <Sync />
        <Reminders />
        <Routes>
          {routes.map((r) => <Route key={r.path} path={r.path} element={r.element} />)}
          <Route path="/connect/callback/:provider" element={<OAuthReturn />} />
          <Route path="*" element={<Navigate to={routes[0].path} replace />} />
        </Routes>
      </main>
    </div>
  );
}
