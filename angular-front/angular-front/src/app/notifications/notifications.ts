import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ClientNotification } from '../../../model/credit.model';
import { CreditService, extractErrorMessage } from '../services/credit';

type NotificationFilter = 'ALL' | 'APPROVED' | 'REJECTED';

@Component({
  selector: 'app-notifications',
  imports: [DatePipe, DecimalPipe],
  templateUrl: './notifications.html',
  styleUrl: './notifications.css',
})
export class Notifications implements OnInit {
  private readonly creditService = inject(CreditService);

  notifications = signal<ClientNotification[]>([]);
  loading = signal(false);
  errorMessage = signal<string | null>(null);
  filter = signal<NotificationFilter>('ALL');

  readonly filterOptions: { value: NotificationFilter; label: string }[] = [
    { value: 'ALL', label: 'Toutes' },
    { value: 'APPROVED', label: 'Acceptées' },
    { value: 'REJECTED', label: 'Refusées' },
  ];

  counts = computed(() => {
    const list = this.notifications();
    return {
      total: list.length,
      approved: list.filter((n) => n.decision === 'APPROVED').length,
      rejected: list.filter((n) => n.decision === 'REJECTED').length,
    };
  });

  filteredNotifications = computed(() => {
    const current = this.filter();
    const list = this.notifications();
    return current === 'ALL' ? list : list.filter((n) => n.decision === current);
  });

  ngOnInit(): void {
    this.load();
  }

  setFilter(filter: NotificationFilter): void {
    this.filter.set(filter);
  }

  load(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.creditService.getMyNotifications().subscribe({
      next: (notifications) => {
        this.notifications.set(notifications);
        this.loading.set(false);
      },
      error: (error) => {
        this.notifications.set([]);
        this.loading.set(false);
        this.errorMessage.set(extractErrorMessage(error, 'Impossible de charger vos notifications.'));
      },
    });
  }

  isApproved(notification: ClientNotification): boolean {
    return notification.decision === 'APPROVED';
  }

  filterCount(filter: NotificationFilter): number {
    if (filter === 'ALL') {
      return this.counts().total;
    }
    return filter === 'APPROVED' ? this.counts().approved : this.counts().rejected;
  }
}
