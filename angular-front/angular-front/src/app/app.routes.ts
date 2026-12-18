import { Routes } from '@angular/router';
import { Accounts } from './accounts/accounts';
import { Advisor } from './advisor/advisor';
import { Bot } from './bot/bot';
import { Credits } from './credits/credits';
import { advisorGuard, authGuard, clientGuard, homeRedirectGuard, loginGuard } from './guards/auth-guards';
import { Login } from './login/login';
import { Notifications } from './notifications/notifications';

export const routes: Routes = [
  { path: 'login', component: Login, canActivate: [loginGuard] },
  { path: '', pathMatch: 'full', canActivate: [homeRedirectGuard], children: [] },
  { path: 'accounts', component: Accounts, canActivate: [authGuard] },
  { path: 'credits', component: Credits, canActivate: [clientGuard] },
  { path: 'notifications', component: Notifications, canActivate: [clientGuard] },
  { path: 'advisor', component: Advisor, canActivate: [advisorGuard] },
  { path: 'bot', component: Bot, canActivate: [clientGuard] },
  { path: '**', redirectTo: '' },
];
