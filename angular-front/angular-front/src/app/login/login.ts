import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../services/auth';

@Component({
  selector: 'app-login',
  imports: [],
  templateUrl: './login.html',
  styleUrl: './login.css',
})
export class Login {
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  readonly retrying = signal(false);

  login(): void {
    this.auth.initError.set(null);
    this.auth.login();
  }

  async retry(): Promise<void> {
    this.retrying.set(true);
    try {
      await this.auth.retryInitialize();
      if (this.auth.authenticated()) {
        await this.router.navigateByUrl(this.auth.dashboardRoute());
      }
    } finally {
      this.retrying.set(false);
    }
  }
}
