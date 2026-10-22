import { Routes } from '@angular/router';
import { Accounts } from './accounts/accounts';
import { Bot } from './bot/bot';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'accounts' },
  { path: 'accounts', component: Accounts },
  { path: 'bot', component: Bot },
  { path: '**', redirectTo: 'accounts' },
];
