import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  CREDIT_SOURCE_LABELS,
  CREDIT_STATUS_LABELS,
  CREDIT_TYPE_LABELS,
  CreditRequest,
  CreditStatus,
} from '../../../model/credit.model';
import { AuthService } from '../services/auth';
import { CreditService, extractErrorMessage } from '../services/credit';

type CreditFilter = 'ALL' | CreditStatus;
type DecisionAction = 'approve' | 'reject';

interface DecisionContext {
  request: CreditRequest;
  action: DecisionAction;
}

@Component({
  selector: 'app-advisor',
  imports: [DecimalPipe, DatePipe, FormsModule],
  templateUrl: './advisor.html',
  styleUrl: './advisor.css',
})
export class Advisor implements OnInit {
  private readonly creditService = inject(CreditService);
  private readonly auth = inject(AuthService);

  protected readonly typeLabels = CREDIT_TYPE_LABELS;
  protected readonly statusLabels = CREDIT_STATUS_LABELS;
  protected readonly sourceLabels = CREDIT_SOURCE_LABELS;

  protected readonly filterOptions: { value: CreditFilter; label: string; icon: string }[] = [
    { value: 'ALL', label: 'Toutes', icon: 'bi-collection' },
    { value: 'PENDING', label: 'En attente', icon: 'bi-hourglass-split' },
    { value: 'APPROVED', label: 'Acceptées', icon: 'bi-check2-circle' },
    { value: 'REJECTED', label: 'Refusées', icon: 'bi-x-circle' },
  ];

  requests = signal<CreditRequest[]>([]);
  loading = signal(false);
  errorMessage = signal<string | null>(null);
  successMessage = signal<string | null>(null);
  filter = signal<CreditFilter>('ALL');
  fromDate = signal('');
  toDate = signal('');

  decision = signal<DecisionContext | null>(null);
  decisionComment = signal('');
  advisorName = signal(this.auth.fullName() || this.auth.username() || 'Conseiller');
  decisionError = signal<string | null>(null);
  submitting = signal(false);

  /** Requests deposited within the selected period (inclusive dates, based on createdAt). */
  periodRequests = computed(() => {
    const from = this.fromDate() ? new Date(this.fromDate() + 'T00:00:00') : null;
    const to = this.toDate() ? new Date(this.toDate() + 'T23:59:59.999') : null;
    return this.requests().filter((request) => {
      const depositedAt = new Date(request.createdAt);
      if (Number.isNaN(depositedAt.getTime())) {
        return true;
      }
      if (from && depositedAt < from) {
        return false;
      }
      return !(to && depositedAt > to);
    });
  });

  counts = computed(() => {
    const list = this.periodRequests();
    return {
      ALL: list.length,
      PENDING: list.filter((request) => request.status === 'PENDING').length,
      APPROVED: list.filter((request) => request.status === 'APPROVED').length,
      REJECTED: list.filter((request) => request.status === 'REJECTED').length,
      DECIDED: list.filter((request) => request.status !== 'PENDING').length,
    };
  });

  /**
   * Délai moyen = somme(DateDécision - DateDépôt) / nombre de demandes traitées.
   * Pending requests are excluded from the calculation.
   */
  averageDecisionDays = computed<number | null>(() => {
    const decided = this.periodRequests().filter(
      (request) => request.status !== 'PENDING' && !!request.decidedAt && !!request.createdAt
    );
    if (decided.length === 0) {
      return null;
    }
    const totalMilliseconds = decided.reduce((sum, request) => {
      const deposited = new Date(request.createdAt).getTime();
      const decidedAt = new Date(request.decidedAt as string).getTime();
      return sum + Math.max(0, decidedAt - deposited);
    }, 0);
    return totalMilliseconds / decided.length / 86_400_000;
  });

  averageDecisionLabel = computed(() => {
    const average = this.averageDecisionDays();
    if (average === null) {
      return '—';
    }
    return (
      new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 1, maximumFractionDigits: 2 }).format(average) + ' j'
    );
  });

  filteredRequests = computed(() => {
    const currentFilter = this.filter();
    const list = this.periodRequests();
    return currentFilter === 'ALL'
      ? list
      : list.filter((request) => request.status === currentFilter);
  });

  hasActiveFilters = computed(() => this.filter() !== 'ALL' || !!this.fromDate() || !!this.toDate());

  channelCounts = computed(() => {
    const list = this.periodRequests();
    const total = list.length;
    const angular = list.filter((request) => request.source !== 'TELEGRAM').length;
    const telegram = list.filter((request) => request.source === 'TELEGRAM').length;
    return {
      total,
      angular,
      telegram,
      angularPct: total === 0 ? 0 : Math.round((angular / total) * 100),
      telegramPct: total === 0 ? 0 : Math.round((telegram / total) * 100),
    };
  });

  acceptanceRate = computed<number | null>(() => {
    const c = this.counts();
    const decided = c.APPROVED + c.REJECTED;
    return decided === 0 ? null : Math.round((c.APPROVED / decided) * 100);
  });

  donutStyle = computed(() => {
    const c = this.counts();
    const total = c.ALL;
    if (total === 0) {
      return { background: 'conic-gradient(#ede9fe 0 100%)' };
    }
    const pendingEnd = (c.PENDING / total) * 100;
    const approvedEnd = pendingEnd + (c.APPROVED / total) * 100;
    return {
      background: `conic-gradient(#f59e0b 0% ${pendingEnd}%, #10b981 ${pendingEnd}% ${approvedEnd}%, #f43f5e ${approvedEnd}% 100%)`,
    };
  });

  pendingPct = computed(() => {
    const c = this.counts();
    return c.ALL === 0 ? 0 : Math.round((c.PENDING / c.ALL) * 100);
  });

  approvedPct = computed(() => {
    const c = this.counts();
    return c.ALL === 0 ? 0 : Math.round((c.APPROVED / c.ALL) * 100);
  });

  rejectedPct = computed(() => {
    const c = this.counts();
    return c.ALL === 0 ? 0 : Math.round((c.REJECTED / c.ALL) * 100);
  });

  ngOnInit(): void {
    this.loadCredits();
  }

  loadCredits(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.creditService.getCredits().subscribe({
      next: (requests) => {
        this.requests.set(requests);
        this.loading.set(false);
      },
      error: (error) => {
        this.requests.set([]);
        this.loading.set(false);
        this.errorMessage.set(
          extractErrorMessage(
            error,
            'Impossible de charger les demandes de crédit. Vérifiez que credit-service et la passerelle sont démarrés.'
          )
        );
      },
    });
  }

  setFilter(filter: CreditFilter): void {
    this.filter.set(filter);
  }

  onFromDateChange(event: Event): void {
    this.fromDate.set((event.target as HTMLInputElement).value);
  }

  onToDateChange(event: Event): void {
    this.toDate.set((event.target as HTMLInputElement).value);
  }

  resetFilters(): void {
    this.fromDate.set('');
    this.toDate.set('');
    this.filter.set('ALL');
  }

  openDecision(request: CreditRequest, action: DecisionAction): void {
    this.decision.set({ request, action });
    this.decisionComment.set('');
    this.decisionError.set(null);
  }

  closeDecision(): void {
    if (this.submitting()) {
      return;
    }
    this.decision.set(null);
    this.decisionError.set(null);
  }

  confirmDecision(): void {
    const context = this.decision();
    if (!context || this.submitting()) {
      return;
    }

    const comment = this.decisionComment().trim();
    if (context.action === 'reject' && comment.length < 3) {
      this.decisionError.set('Veuillez saisir un motif de refus (3 caractères minimum).');
      return;
    }

    this.submitting.set(true);
    this.decisionError.set(null);
    const payload = {
      advisorName: this.advisorName().trim() || 'Conseiller',
      comment: comment || undefined,
    };

    const call$ =
      context.action === 'approve'
        ? this.creditService.approveCredit(context.request.id, payload)
        : this.creditService.rejectCredit(context.request.id, payload);

    call$.subscribe({
      next: (updated) => {
        this.submitting.set(false);
        this.decision.set(null);
        const label = updated.status === 'APPROVED' ? 'acceptée' : 'refusée';
        const reference = updated.reference ?? `#${updated.id}`;
        this.successMessage.set(`Demande ${reference} ${label} avec succès.`);
        this.loadCredits();
      },
      error: (error) => {
        this.submitting.set(false);
        this.decisionError.set(extractErrorMessage(error, 'Impossible de traiter cette demande. Réessayez.'));
      },
    });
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

  sourceIcon(request: CreditRequest): string {
    return request.source === 'TELEGRAM' ? 'bi-telegram' : 'bi-window';
  }

  channelClass(request: CreditRequest): string {
    return request.source === 'TELEGRAM' ? 'channel-telegram' : 'channel-angular';
  }

  initials(name?: string): string {
    const value = (name || 'Client').trim();
    const parts = value.split(/\s+/).filter(Boolean);
    if (parts.length === 0) {
      return 'CL';
    }
    if (parts.length === 1) {
      return parts[0].slice(0, 2).toUpperCase();
    }
    return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
  }
}
