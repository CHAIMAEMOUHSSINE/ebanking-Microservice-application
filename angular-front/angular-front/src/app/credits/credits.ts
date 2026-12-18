import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import {
  CREDIT_STATUS_LABELS,
  CREDIT_TYPE_LABELS,
  CreditRequest,
  CreditStatus,
  TelegramAssociationCode,
  TelegramLinkStatus,
} from '../../../model/credit.model';
import { AuthService } from '../services/auth';
import { CreditService, extractErrorMessage, extractFieldErrors } from '../services/credit';

@Component({
  selector: 'app-credits',
  imports: [ReactiveFormsModule, DecimalPipe, DatePipe],
  templateUrl: './credits.html',
  styleUrl: './credits.css',
})
export class Credits implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly creditService = inject(CreditService);
  readonly auth = inject(AuthService);

  protected readonly typeLabels = CREDIT_TYPE_LABELS;
  protected readonly statusLabels = CREDIT_STATUS_LABELS;
  protected readonly durationOptions = [12, 24, 36, 48, 60];

  requests = signal<CreditRequest[]>([]);
  loadingRequests = signal(false);
  submitting = signal(false);
  errorMessage = signal<string | null>(null);
  successMessage = signal<string | null>(null);
  fieldErrors = signal<Record<string, string>>({});

  telegramStatus = signal<TelegramLinkStatus | null>(null);
  telegramCode = signal<TelegramAssociationCode | null>(null);
  telegramLoading = signal(false);
  telegramError = signal<string | null>(null);
  telegramMessage = signal<string | null>(null);

  form = this.fb.group({
    amount: this.fb.control<number | null>(50000, [
      Validators.required,
      Validators.min(100),
      Validators.max(10_000_000),
    ]),
    durationMonths: this.fb.control<number | null>(36, [
      Validators.required,
      Validators.min(6),
      Validators.max(360),
    ]),
  });

  counts = computed(() => {
    const list = this.requests();
    return {
      total: list.length,
      pending: list.filter((request) => request.status === 'PENDING').length,
      approved: list.filter((request) => request.status === 'APPROVED').length,
      rejected: list.filter((request) => request.status === 'REJECTED').length,
    };
  });

  ngOnInit(): void {
    this.loadRequests();
    this.loadTelegramStatus();
  }

  loadRequests(): void {
    this.loadingRequests.set(true);
    this.creditService.getMyCredits().subscribe({
      next: (requests) => {
        this.requests.set(requests);
        this.loadingRequests.set(false);
      },
      error: (error) => {
        this.requests.set([]);
        this.loadingRequests.set(false);
        this.errorMessage.set(extractErrorMessage(error, 'Impossible de charger vos demandes de crédit.'));
      },
    });
  }

  refreshRequests(): void {
    this.errorMessage.set(null);
    this.loadRequests();
  }

  submit(): void {
    if (this.submitting()) {
      return;
    }
    this.errorMessage.set(null);
    this.successMessage.set(null);
    this.fieldErrors.set({});

    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }

    const raw = this.form.getRawValue();
    this.submitting.set(true);
    this.creditService
      .createCredit({
        amount: Number(raw.amount),
        durationMonths: Number(raw.durationMonths),
      })
      .subscribe({
        next: (created) => {
          this.submitting.set(false);
          const reference = created.reference ?? `#${created.id}`;
          this.successMessage.set(
            `Demande ${reference} confirmée et envoyée — statut : ${CREDIT_STATUS_LABELS[created.status]}.`
          );
          this.form.reset({ amount: 50000, durationMonths: 36 });
          this.loadRequests();
        },
        error: (error) => {
          this.submitting.set(false);
          this.fieldErrors.set(extractFieldErrors(error));
          this.errorMessage.set(extractErrorMessage(error, "Impossible d'envoyer la demande de crédit."));
        },
      });
  }

  // ---------------------------------------------------------------- Telegram association

  loadTelegramStatus(): void {
    this.creditService.getTelegramStatus().subscribe({
      next: (status) => this.telegramStatus.set(status),
      error: () => this.telegramStatus.set(null),
    });
  }

  generateTelegramCode(): void {
    if (this.telegramLoading()) {
      return;
    }
    this.telegramLoading.set(true);
    this.telegramError.set(null);
    this.telegramMessage.set(null);
    this.creditService.generateTelegramCode().subscribe({
      next: (code) => {
        this.telegramLoading.set(false);
        this.telegramCode.set(code);
      },
      error: (error) => {
        this.telegramLoading.set(false);
        this.telegramError.set(extractErrorMessage(error, "Impossible de générer le code d'association Telegram."));
      },
    });
  }

  refreshTelegramStatus(): void {
    this.telegramLoading.set(true);
    this.telegramError.set(null);
    this.creditService.getTelegramStatus().subscribe({
      next: (status) => {
        this.telegramLoading.set(false);
        this.telegramStatus.set(status);
        if (status.linked) {
          this.telegramCode.set(null);
          this.telegramMessage.set('Compte Telegram associé avec succès !');
        } else {
          this.telegramMessage.set("Le compte Telegram n'est pas encore associé. Envoyez le code au bot puis réessayez.");
        }
      },
      error: (error) => {
        this.telegramLoading.set(false);
        this.telegramError.set(extractErrorMessage(error, 'Impossible de vérifier le statut Telegram.'));
      },
    });
  }

  unlinkTelegram(): void {
    this.telegramLoading.set(true);
    this.telegramError.set(null);
    this.telegramMessage.set(null);
    this.creditService.unlinkTelegram().subscribe({
      next: () => {
        this.telegramLoading.set(false);
        this.telegramCode.set(null);
        this.telegramMessage.set('Compte Telegram dissocié.');
        this.loadTelegramStatus();
      },
      error: (error) => {
        this.telegramLoading.set(false);
        this.telegramError.set(extractErrorMessage(error, 'Impossible de dissocier le compte Telegram.'));
      },
    });
  }

  copyCode(): void {
    const code = this.telegramCode()?.code;
    if (!code) {
      return;
    }
    navigator.clipboard?.writeText(code).then(
      () => this.telegramMessage.set('Code copié dans le presse-papiers.'),
      () => this.telegramMessage.set(`Copiez le code manuellement : ${code}`)
    );
  }

  // ---------------------------------------------------------------- helpers

  setDuration(months: number): void {
    this.form.controls.durationMonths.setValue(months);
    this.form.controls.durationMonths.markAsDirty();
  }

  get amountControl() {
    return this.form.controls.amount;
  }

  get durationControl() {
    return this.form.controls.durationMonths;
  }

  isInvalid(control: 'amount' | 'durationMonths'): boolean {
    const c = this.form.controls[control];
    return c.invalid && (c.touched || c.dirty);
  }

  serverError(field: string): string | null {
    return this.fieldErrors()[field] ?? null;
  }

  statusClass(status: CreditStatus): string {
    switch (status) {
      case 'APPROVED':
        return 'status-approved';
      case 'REJECTED':
        return 'status-rejected';
      default:
        return 'status-pending';
    }
  }
}
