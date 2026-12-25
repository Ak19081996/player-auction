import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { SessionStore } from './core/session';
import { Auction } from './pages/auction';
import { LeagueForm } from './pages/league-form';
import { LeagueShell } from './pages/league-shell';
import { Leagues } from './pages/leagues';
import { Overview } from './pages/overview';
import { Players } from './pages/players';
import { Setup } from './pages/setup';
import { SignIn } from './pages/sign-in';
import { Squads } from './pages/squads';

const signedIn: CanActivateFn = async (_, state) => {
  const session = inject(SessionStore), router = inject(Router);
  const known = await session.load().catch(() => null); // the sign-in page explains a lost connection
  return known?.email ? true : router.createUrlTree(['/sign-in'], { queryParams: { to: state.url === '/' ? undefined : state.url } });
};

export const routes: Routes = [
  { path: 'sign-in', component: SignIn },
  {
    path: '',
    canActivate: [signedIn],
    children: [
      { path: '', pathMatch: 'full', component: Leagues },
      { path: 'leagues/new', component: LeagueForm },
      {
        path: 'leagues/:id',
        component: LeagueShell,
        children: [
          { path: 'overview', component: Overview },
          { path: 'players', component: Players },
          { path: 'setup', component: Setup },
          { path: 'auction', component: Auction },
          { path: 'squads', component: Squads },
          { path: 'edit', component: LeagueForm },
          { path: '**', redirectTo: 'overview' },
        ],
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
