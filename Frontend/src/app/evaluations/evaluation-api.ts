import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_URL } from '../api';
import {
  Evaluation,
  PendingAppointment,
  Provider,
  ProviderRating,
  ReviewInput,
} from './evaluation.model';

const EVALUATIONS = `${API_URL}/api/evaluations`;
const PROVIDERS = `${API_URL}/api/providers`;

@Injectable({ providedIn: 'root' })
export class EvaluationApi {
  private readonly http = inject(HttpClient);

  providers(): Observable<Provider[]> {
    return this.http.get<Provider[]>(PROVIDERS);
  }

  provider(id: string): Observable<Provider> {
    return this.http.get<Provider>(`${PROVIDERS}/${encodeURIComponent(id)}`);
  }

  rating(providerId: string): Observable<ProviderRating> {
    return this.http.get<ProviderRating>(
      `${EVALUATIONS}/provider/${encodeURIComponent(providerId)}/rating`,
    );
  }

  byProvider(providerId: string): Observable<Evaluation[]> {
    return this.http.get<Evaluation[]>(`${EVALUATIONS}/provider/${encodeURIComponent(providerId)}`);
  }

  byUser(userId: number): Observable<Evaluation[]> {
    return this.http.get<Evaluation[]>(`${EVALUATIONS}/user/${userId}`);
  }

  pending(): Observable<PendingAppointment[]> {
    return this.http.get<PendingAppointment[]>(`${EVALUATIONS}/pending`);
  }

  create(appointmentId: string, review: ReviewInput): Observable<Evaluation> {
    return this.http.post<Evaluation>(EVALUATIONS, { appointmentId, ...review });
  }

  update(id: string, review: ReviewInput): Observable<Evaluation> {
    return this.http.put<Evaluation>(`${EVALUATIONS}/${encodeURIComponent(id)}`, review);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${EVALUATIONS}/${encodeURIComponent(id)}`);
  }
}
