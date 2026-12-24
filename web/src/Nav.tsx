import { useState } from 'react';
import { NavLink, useLocation } from 'react-router-dom';
import { routes } from './routes';
import { useGet } from './ui';

/** Areas the primary role has switched off are left out of the menu. Their pages still open by address. */
const OPTIONAL: Record<string, string> = { '/student': 'student', '/work': 'work', '/business': 'business', '/learning': 'learning', '/wellness': 'wellness', '/family': 'family', '/money': 'money' };

/** Shown first on a narrow screen; the rest sit behind More. */
const MAIN = ['/today', '/schedule', '/tasks', '/goals'];

export default function Nav() {
  const [openAt, setOpenAt] = useState<string>();
  const here = useLocation().pathname;
  const more = openAt === here;
  const profiles = useGet<any[]>('/profiles');
  const areas: string[] | undefined = profiles.data?.find((p) => p.isPrimary)?.areas?.split(',');
  return (
    <nav aria-label="Main" className={more ? 'open' : ''}>
      <strong>My365Days</strong>
      {routes.filter((r) => !areas || !OPTIONAL[r.path] || areas.includes(OPTIONAL[r.path])).map((r) => <NavLink key={r.path} to={r.path} className={({ isActive }) => `${isActive ? 'active' : ''} ${MAIN.includes(r.path) ? 'main-link' : ''}`}>{r.label}</NavLink>)}
      <button className="more" aria-expanded={more} onClick={() => setOpenAt(more ? undefined : here)}>{more ? 'Close' : 'More'}</button>
    </nav>
  );
}
