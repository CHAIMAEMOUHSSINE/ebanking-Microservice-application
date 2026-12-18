export type CreditStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

export type CreditType = 'PERSONAL' | 'AUTO' | 'MORTGAGE' | 'BUSINESS';

export type CreditSource = 'WEB' | 'TELEGRAM';

export interface CreditRequest {
  id: number;
  reference?: string;
  customerId: number;
  customerName?: string;
  creditType: CreditType;
  amount: number;
  durationMonths: number;
  purpose: string;
  status: CreditStatus;
  source: CreditSource;
  createdAt: string;
  updatedAt?: string;
  advisorName?: string;
  advisorComment?: string;
  decidedAt?: string;
}

/**
 * Payload sent by Angular when a client confirms a credit request.
 * There is intentionally no customerId: the backend derives the client from the Keycloak token.
 */
export interface CreateCreditRequest {
  amount: number;
  durationMonths: number;
  creditType?: CreditType;
  purpose?: string;
}

export interface UpdateCreditRequest {
  creditType?: CreditType;
  amount: number;
  durationMonths: number;
  purpose?: string;
}

export interface CreditDecisionRequest {
  advisorName?: string;
  comment?: string;
}

export interface ApiError {
  status?: number;
  error?: string;
  message?: string;
  fieldErrors?: Record<string, string>;
}

export interface CreditStatistics {
  total: number;
  pending: number;
  approved: number;
  rejected: number;
  decidedCount: number;
  averageDecisionDays: number;
}

export interface TelegramAssociationCode {
  code: string;
  expiresAt: string;
  botUsername: string;
  deepLink: string;
}

export interface TelegramLinkStatus {
  linked: boolean;
  customerId?: number;
  customerName?: string;
  email?: string;
  telegramUserId?: number;
  linkedAt?: string;
}

export interface ClientNotification {
  id: number;
  eventId: string;
  reference?: string;
  customerId: number;
  customerName?: string;
  title: string;
  message: string;
  decision: 'APPROVED' | 'REJECTED' | string;
  advisorName?: string;
  advisorComment?: string;
  channel?: string;
  amount?: number;
  decidedAt?: string;
  receivedAt: string;
  readAt?: string;
}

export const CREDIT_TYPE_LABELS: Record<CreditType, string> = {
  PERSONAL: 'Crédit personnel',
  AUTO: 'Crédit auto',
  MORTGAGE: 'Crédit immobilier',
  BUSINESS: 'Crédit professionnel',
};

export const CREDIT_STATUS_LABELS: Record<CreditStatus, string> = {
  PENDING: 'En attente',
  APPROVED: 'Acceptée',
  REJECTED: 'Refusée',
};

export const CREDIT_SOURCE_LABELS: Record<CreditSource, string> = {
  WEB: 'Angular',
  TELEGRAM: 'Telegram',
};
