import { Injectable, computed, inject, signal } from '@angular/core';
import { OAuthService } from 'angular-oauth2-oidc';

export const KEYCLOAK_ISSUER = 'http://localhost:8080/realms/ebank';
export const KEYCLOAK_CLIENT_ID = 'ebank-frontend';

interface JwtClaims {
  sub?: string;
  email?: string;
  name?: string;
  preferred_username?: string;
  given_name?: string;
  family_name?: string;
  customer_id?: string | number;
  exp?: number;
  realm_access?: { roles?: string[] };
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly oauth = inject(OAuthService);
  private initPromise: Promise<void> | null = null;

  readonly initialized = signal(false);
  readonly authenticated = signal(false);
  readonly roles = signal<string[]>([]);
  readonly username = signal('');
  readonly fullName = signal('');
  readonly email = signal('');
  readonly customerId = signal<string | null>(null);
  readonly initError = signal<string | null>(null);

  readonly isAdvisor = computed(() => this.roles().includes('ROLE_CONSEILLER'));
  readonly isClient = computed(() => this.roles().includes('ROLE_CLIENT'));
  readonly dashboardRoute = computed(() => (this.isAdvisor() ? '/advisor' : '/credits'));

  initialize(): Promise<void> {
    if (this.initPromise) {
      return this.initPromise;
    }
    this.initPromise = this.doInitialize();
    return this.initPromise;
  }

  retryInitialize(): Promise<void> {
    this.initPromise = null;
    return this.initialize();
  }

  private async doInitialize(): Promise<void> {
    this.oauth.configure({
      issuer: KEYCLOAK_ISSUER,
      clientId: KEYCLOAK_CLIENT_ID,
      redirectUri: window.location.origin + '/',
      postLogoutRedirectUri: window.location.origin + '/login',
      responseType: 'code',
      scope: 'openid profile email',
      showDebugInformation: false,
      requireHttps: false,
      strictDiscoveryDocumentValidation: false,
      clearHashAfterLogin: true,
    });
    this.oauth.events.subscribe(() => this.syncFromToken());

    try {
      await this.oauth.loadDiscoveryDocumentAndTryLogin();
      this.syncFromToken();
      this.initError.set(null);
    } catch {
      this.initError.set(
        'Impossible de contacter Keycloak. Vérifiez que Keycloak est démarré sur http://localhost:8080 (realm "ebank").'
      );
      this.syncFromToken();
    } finally {
      this.initialized.set(true);
    }
  }

  login(): void {
    this.oauth.initCodeFlow();
  }

  logout(): void {
    this.oauth.logOut();
    this.clearSession();
  }

  accessToken(): string {
    return this.oauth.getAccessToken() || '';
  }

  hasRole(role: string): boolean {
    return this.roles().includes(role);
  }

  private syncFromToken(): void {
    const token = this.oauth.getAccessToken();
    const claims = token ? this.decodeJwt(token) : null;
    const valid = !!claims && (!claims.exp || claims.exp * 1000 > Date.now());

    this.authenticated.set(valid);
    if (!valid || !claims) {
      this.roles.set([]);
      this.username.set('');
      this.fullName.set('');
      this.email.set('');
      this.customerId.set(null);
      return;
    }

    this.roles.set(claims.realm_access?.roles ?? []);
    this.username.set(claims.preferred_username ?? '');
    const composedName = [claims.given_name, claims.family_name].filter(Boolean).join(' ');
    this.fullName.set(claims.name || composedName || claims.preferred_username || '');
    this.email.set(claims.email ?? '');
    this.customerId.set(claims.customer_id != null ? String(claims.customer_id) : null);
  }

  private clearSession(): void {
    this.authenticated.set(false);
    this.roles.set([]);
    this.username.set('');
    this.fullName.set('');
    this.email.set('');
    this.customerId.set(null);
  }

  private decodeJwt(token: string): JwtClaims | null {
    try {
      const payload = token.split('.')[1];
      if (!payload) {
        return null;
      }
      const normalized = payload.replace(/-/g, '+').replace(/_/g, '/');
      const padded = normalized.padEnd(normalized.length + ((4 - (normalized.length % 4)) % 4), '=');
      const binary = atob(padded);
      const json = decodeURIComponent(
        Array.from(binary)
          .map((char) => '%' + char.charCodeAt(0).toString(16).padStart(2, '0'))
          .join('')
      );
      return JSON.parse(json) as JwtClaims;
    } catch {
      return null;
    }
  }
}
