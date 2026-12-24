import { ReactElement } from 'react';
import Day from './pages/Day';
import Goals from './pages/Goals';
import Tasks from './pages/Tasks';
import Routines from './pages/Routines';
import Settings from './pages/Settings';

export const routes: { path: string; label: string; element: ReactElement }[] = [
  { path: '/plan', label: 'Plan', element: <Day /> },
  { path: '/goals', label: 'Goals', element: <Goals /> },
  { path: '/tasks', label: 'Tasks', element: <Tasks /> },
  { path: '/routines', label: 'Routines', element: <Routines /> },
  { path: '/settings', label: 'Settings', element: <Settings /> },
];
