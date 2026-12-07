import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Beneficiary,
  BeneficiaryRequest,
  StoredEvent,
  Transfer,
  TransferRequest,
  TransferStatus,
} from './models';

/** Accès aux micro-services, toujours via la passerelle (/api, proxifié vers le port 8888). */
@Injectable({ providedIn: 'root' })
export class BankApiService {
  private readonly http = inject(HttpClient);

  beneficiaries(keyword = ''): Observable<Beneficiary[]> {
    const params = keyword ? new HttpParams().set('keyword', keyword) : undefined;
    return this.http.get<Beneficiary[]>('/api/beneficiaries', { params });
  }

  createBeneficiary(body: BeneficiaryRequest): Observable<{ id: string }> {
    return this.http.post<{ id: string }>('/api/beneficiaries', body);
  }

  updateBeneficiary(id: string, body: BeneficiaryRequest): Observable<{ id: string }> {
    return this.http.put<{ id: string }>(`/api/beneficiaries/${id}`, body);
  }

  deleteBeneficiary(id: string): Observable<{ id: string }> {
    return this.http.delete<{ id: string }>(`/api/beneficiaries/${id}`);
  }

  transfers(status?: TransferStatus | ''): Observable<Transfer[]> {
    const params = status ? new HttpParams().set('status', status) : undefined;
    return this.http.get<Transfer[]>('/api/transfers', { params });
  }

  createTransfer(body: TransferRequest): Observable<{ id: string }> {
    return this.http.post<{ id: string }>('/api/transfers', body);
  }

  changeStatus(id: string, status: TransferStatus, reason = ''): Observable<unknown> {
    return this.http.patch(`/api/transfers/${id}/status`, { status, reason });
  }

  transferEvents(id: string): Observable<StoredEvent[]> {
    return this.http.get<StoredEvent[]>(`/api/transfers/${id}/events`);
  }

  chat(message: string): Observable<{ answer: string }> {
    return this.http.post<{ answer: string }>('/api/chat', { message });
  }
}

/** Message d'erreur lisible, issu du corps { error } renvoyé par les services. */
export function errorMessage(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    if (err.error && typeof err.error === 'object' && 'error' in err.error) {
      return String(err.error.error);
    }
    if (err.status === 403) return "Action réservée à l'administrateur.";
    if (err.status === 401) return 'Session expirée. Reconnectez-vous.';
    if (err.status === 0) return 'Service injoignable. Vérifiez que la passerelle est démarrée.';
  }
  return 'Une erreur est survenue. Réessayez.';
}

/**
 * Les projections sont mises à jour de façon asynchrone (cohérence à terme) :
 * on rafraîchit une première fois rapidement, puis une seconde fois pour les projections lentes.
 */
export function afterProjection(action: () => void, delaysMs: number[] = [800, 3000]): void {
  delaysMs.forEach((d) => setTimeout(action, d));
}
