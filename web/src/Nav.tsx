import { NavLink } from 'react-router-dom';
import { routes } from './routes';
import { useGet } from './ui';

/** Areas the primary role has switched off are left out of the menu. Their pages still open by address. */
const OPTIONAL: Record<string, string> = { '/student': 'student', '/work': 'work', '/business': 'business', '/learning': 'learning', '/wellness': 'wellness', '/family': 'family', '/money': 'money' };

export default function Nav() {
  const profiles = useGet<any[]>('/profiles');
  const areas: string[] | undefined = profiles.data?.find((p) => p.isPrimary)?.areas?.split(',');
  return (
    <nav aria-label="Main">
      <strong>My365Days</strong>
      {routes.filter((r) => !areas || !OPTIONAL[r.path] || areas.includes(OPTIONAL[r.path])).map((r) => <NavLink key={r.path} to={r.path}>{r.label}</NavLink>)}
    </nav>
  );
}
