import { ReactElement } from 'react';
import Today from './pages/Today';
import Daily from './pages/Daily';
import Import from './pages/Import';
import Dashboard from './pages/Dashboard';
import Weekly from './pages/Weekly';
import Money from './pages/Money';
import Focus from './pages/Focus';
import Day from './pages/Day';
import Goals from './pages/Goals';
import Tasks from './pages/Tasks';
import Routines from './pages/Routines';
import Settings from './pages/Settings';

export const routes: { path: string; label: string; element: ReactElement }[] = [
  { path: '/today', label: 'Today', element: <Today /> },
  { path: '/daily', label: 'Daily log', element: <Daily /> },
  { path: '/plan', label: 'Plan', element: <Day /> },
  { path: '/goals', label: 'Goals', element: <Goals /> },
  { path: '/tasks', label: 'Tasks', element: <Tasks /> },
  { path: '/routines', label: 'Routines', element: <Routines /> },
  { path: '/focus', label: 'Focus', element: <Focus /> },
  { path: '/dashboard', label: 'Dashboard', element: <Dashboard /> },
  { path: '/weekly', label: 'Weekly', element: <Weekly /> },
  { path: '/money', label: 'Money', element: <Money /> },
  { path: '/import', label: 'Import', element: <Import /> },
  { path: '/settings', label: 'Settings', element: <Settings /> },
];
