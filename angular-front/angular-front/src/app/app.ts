import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { AuthService } from './services/auth';

@Component({
  selector: 'app-root',
  imports: [RouterLink, RouterLinkActive, RouterOutlet, DatePipe],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly sidebarOpen = signal(false);
  readonly today = new Date();

  private readonly url = toSignal(
    this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      map((event) => event.urlAfterRedirects)
    ),
    { initialValue: this.router.url }
  );

  readonly isLoginRoute = computed(() => this.url().startsWith('/login'));
  readonly showShell = computed(() => this.auth.authenticated() && !this.isLoginRoute());

  readonly pageTitle = computed(() => {
    const path = this.url().split('?')[0];
    if (path.startsWith('/advisor')) {
      return 'Tableau de bord';
    }
    if (path.startsWith('/notifications')) {
      return 'Notifications';
    }
    if (path.startsWith('/credits')) {
      return 'Crédits';
    }
    if (path.startsWith('/accounts')) {
      return 'Mes comptes';
    }
    if (path.startsWith('/bot')) {
      return 'Assistant IA';
    }
    return 'eBank';
  });

  readonly initials = computed(() => {
    const name = (this.auth.fullName() || this.auth.username() || 'EB').trim();
    const parts = name.split(/\s+/).filter(Boolean);
    if (parts.length === 0) {
      return 'EB';
    }
    if (parts.length === 1) {
      return parts[0].slice(0, 2).toUpperCase();
    }
    return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
  });

  constructor() {
    this.router.events
      .pipe(filter((event) => event instanceof NavigationEnd))
      .subscribe(() => this.sidebarOpen.set(false));
  }

  toggleSidebar(): void {
    this.sidebarOpen.update((open) => !open);
  }

  closeSidebar(): void {
    this.sidebarOpen.set(false);
  }

  logout(): void {
    this.auth.logout();
  }
}
