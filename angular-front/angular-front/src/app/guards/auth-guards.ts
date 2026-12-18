import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth';

export const authGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  await auth.initialize();
  return auth.authenticated() ? true : router.createUrlTree(['/login']);
};

export const clientGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  await auth.initialize();
  if (!auth.authenticated()) {
    return router.createUrlTree(['/login']);
  }
  return auth.isClient() ? true : router.createUrlTree([auth.dashboardRoute()]);
};

export const advisorGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  await auth.initialize();
  if (!auth.authenticated()) {
    return router.createUrlTree(['/login']);
  }
  return auth.isAdvisor() ? true : router.createUrlTree([auth.dashboardRoute()]);
};

export const homeRedirectGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  await auth.initialize();
  if (!auth.authenticated()) {
    return router.createUrlTree(['/login']);
  }
  return router.createUrlTree([auth.dashboardRoute()]);
};

export const loginGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  await auth.initialize();
  return auth.authenticated() ? router.createUrlTree([auth.dashboardRoute()]) : true;
};
