import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { AuthService } from '../services/auth';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  // Do not attach the eBank access token to Keycloak/OIDC discovery & token calls.
  if (req.url.includes('/realms/') || req.url.includes('/protocol/openid-connect/')) {
    return next(req);
  }
  const token = inject(AuthService).accessToken();
  if (!token) {
    return next(req);
  }
  return next(req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
};
