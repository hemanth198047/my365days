import { ReactElement } from 'react';
import Today from './pages/Today';
import Start from './pages/Start';
import Builder from './pages/Builder';
import Daily from './pages/Daily';
import Import from './pages/Import';
import Dashboard from './pages/Dashboard';
import Weekly from './pages/Weekly';
import Money from './pages/Money';
import Focus from './pages/Focus';
import Calendar from './pages/Calendar';
import Replan from './pages/Replan';
import Reviews from './pages/Reviews';
import Coach from './pages/Coach';
import Family from './pages/Family';
import Area from './pages/Area';
import Connect from './pages/Connect';
import Board from './pages/Board';
import Roadmap from './pages/Roadmap';
import Schedule from './pages/Schedule';
import Search from './pages/Search';
import Day from './pages/Day';
import Goals from './pages/Goals';
import Insights from './pages/Insights';
import Roles from './pages/Roles';
import Tasks from './pages/Tasks';
import Routines from './pages/Routines';
import Settings from './pages/Settings';

export const routes: { path: string; label: string; element: ReactElement }[] = [
  { path: '/today', label: 'Today', element: <Today /> },
  { path: '/roles', label: 'My roles', element: <Roles /> },
  { path: '/start', label: 'Get started', element: <Start /> },
  { path: '/build', label: 'Build schedule', element: <Builder /> },
  { path: '/daily', label: 'Daily log', element: <Daily /> },
  { path: '/plan', label: 'Plan', element: <Day /> },
  { path: '/schedule', label: 'Schedule', element: <Schedule /> },
  { path: '/calendar', label: 'Calendar', element: <Calendar /> },
  { path: '/replan', label: 'Replan', element: <Replan /> },
  { path: '/coach', label: 'Coach', element: <Coach /> },
  { path: '/family', label: 'Family', element: <Family /> },
  { path: '/goals', label: 'Goals', element: <Goals /> },
  { path: '/tasks', label: 'Tasks', element: <Tasks /> },
  { path: '/board', label: 'Board', element: <Board /> },
  { path: '/roadmap', label: 'Roadmap', element: <Roadmap /> },
  { path: '/search', label: 'Search', element: <Search /> },
  { path: '/routines', label: 'Routines', element: <Routines /> },
  { path: '/focus', label: 'Focus', element: <Focus /> },
  { path: '/dashboard', label: 'Dashboard', element: <Dashboard /> },
  { path: '/insights', label: 'Insights', element: <Insights /> },
  { path: '/weekly', label: 'Weekly', element: <Weekly /> },
  { path: '/reviews', label: 'Reviews', element: <Reviews /> },
  { path: '/student', label: 'Study', element: <Area key="student" area="student" title="Study" /> },
  { path: '/work', label: 'Work', element: <Area key="work" area="work" title="Work" /> },
  { path: '/business', label: 'Business', element: <Area key="business" area="business" title="Business" /> },
  { path: '/learning', label: 'Learning', element: <Area key="learning" area="learning" title="Learning" /> },
  { path: '/wellness', label: 'Wellness', element: <Area key="wellness" area="wellness" title="Wellness" /> },
  { path: '/money', label: 'Money', element: <Money /> },
  { path: '/connect', label: 'Connect', element: <Connect /> },
  { path: '/import', label: 'Import', element: <Import /> },
  { path: '/settings', label: 'Settings', element: <Settings /> },
];
