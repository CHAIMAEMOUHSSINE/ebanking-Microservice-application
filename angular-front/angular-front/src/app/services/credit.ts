import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  ApiError,
  ClientNotification,
  CreateCreditRequest,
  CreditDecisionRequest,
  CreditRequest,
  CreditStatistics,
  CreditStatus,
  TelegramAssociationCode,
  TelegramLinkStatus,
  UpdateCreditRequest,
} from '../../../model/credit.model';

@Injectable({ providedIn: 'root' })
export class CreditService {
  private readonly http = inject(HttpClient);
  private readonly apiBase = 'http://localhost:9999';
  private readonly creditsUrl = `${this.apiBase}/api/credits`;
  private readonly telegramUrl = `${this.apiBase}/api/telegram`;
  private readonly notificationsUrl = `${this.apiBase}/api/notifications`;

  // ---------------------------------------------------------------- credits (client)

  getMyCredits(): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(`${this.creditsUrl}/me`);
  }

  createCredit(request: CreateCreditRequest): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(this.creditsUrl, request);
  }

  // ---------------------------------------------------------------- credits (advisor)

  getCredits(status?: CreditStatus): Observable<CreditRequest[]> {
    let params = new HttpParams();
    if (status) {
      params = params.set('status', status);
    }
    return this.http.get<CreditRequest[]>(this.creditsUrl, { params });
  }

  getStatistics(from?: string, to?: string): Observable<CreditStatistics> {
    let params = new HttpParams();
    if (from) {
      params = params.set('from', from);
    }
    if (to) {
      params = params.set('to', to);
    }
    return this.http.get<CreditStatistics>(`${this.creditsUrl}/statistics`, { params });
  }

  updateCredit(id: number, request: UpdateCreditRequest): Observable<CreditRequest> {
    return this.http.put<CreditRequest>(`${this.creditsUrl}/${id}`, request);
  }

  approveCredit(id: number, decision: CreditDecisionRequest = {}): Observable<CreditRequest> {
    return this.http.patch<CreditRequest>(`${this.creditsUrl}/${id}/approve`, decision);
  }

  rejectCredit(id: number, decision: CreditDecisionRequest): Observable<CreditRequest> {
    return this.http.patch<CreditRequest>(`${this.creditsUrl}/${id}/reject`, decision);
  }

  deleteCredit(id: number): Observable<void> {
    return this.http.delete<void>(`${this.creditsUrl}/${id}`);
  }

  // ---------------------------------------------------------------- Telegram association

  generateTelegramCode(): Observable<TelegramAssociationCode> {
    return this.http.post<TelegramAssociationCode>(`${this.telegramUrl}/association-code`, {});
  }

  getTelegramStatus(): Observable<TelegramLinkStatus> {
    return this.http.get<TelegramLinkStatus>(`${this.telegramUrl}/status`);
  }

  unlinkTelegram(): Observable<void> {
    return this.http.delete<void>(`${this.telegramUrl}/association`);
  }

  // ---------------------------------------------------------------- notifications

  getMyNotifications(): Observable<ClientNotification[]> {
    return this.http.get<ClientNotification[]>(`${this.notificationsUrl}/me`);
  }
}

export function extractFieldErrors(error: unknown): Record<string, string> {
  const httpError = error as HttpErrorResponse;
  const apiError = httpError?.error as ApiError | undefined;
  return apiError?.fieldErrors ?? {};
}

export function extractErrorMessage(error: unknown, fallback: string): string {
  const httpError = error as HttpErrorResponse;
  const apiError = httpError?.error as ApiError | undefined;
  if (apiError?.fieldErrors && Object.keys(apiError.fieldErrors).length > 0) {
    return Object.values(apiError.fieldErrors).join(' ');
  }
  if (apiError?.message) {
    return apiError.message;
  }
  if (httpError?.status === 0) {
    return 'Serveur injoignable. Vérifiez que la passerelle et les microservices sont démarrés.';
  }
  if (httpError?.status === 401) {
    return 'Session expirée ou non authentifiée. Veuillez vous reconnecter.';
  }
  if (httpError?.status === 403) {
    return "Vous n'avez pas les droits nécessaires pour cette action.";
  }
  return fallback;
}
