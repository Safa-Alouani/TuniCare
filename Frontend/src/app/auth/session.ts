import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { API_URL } from '../api';

export interface SessionUser {
  id: number;
  firstName: string;
  lastName: string;
  roles: string[];
}

interface LoginResponse {
  accessToken: string;
  expiresAt: string;
  user: SessionUser;
}

const STORAGE_KEY = 'tunicare.session';

/** Session de l'utilisateur, conservée jusqu'à la fermeture de l'onglet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);
  private readonly current = signal(this.restore());

  readonly user = computed(() => this.current()?.user ?? null);

  login(email: string, password: string): Observable<LoginResponse> {
    return this.http
      .post<LoginResponse>(`${API_URL}/user-service/api/auth/login`, { email, password })
      .pipe(tap((response) => this.store(response)));
  }

  /** Token encore valide, ou null. Un token expiré ferme la session. */
  token(): string | null {
    const session = this.current();
    if (session && Date.parse(session.expiresAt) <= Date.now()) {
      this.clear();
      return null;
    }
    return session?.accessToken ?? null;
  }

  isPatient(): boolean {
    return this.user()?.roles.includes('ROLE_INSURED') ?? false;
  }

  clear(): void {
    sessionStorage.removeItem(STORAGE_KEY);
    this.current.set(null);
  }

  private store({ accessToken, expiresAt, user }: LoginResponse): void {
    const { id, firstName, lastName, roles } = user;
    const session = { accessToken, expiresAt, user: { id, firstName, lastName, roles } };
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(session));
    this.current.set(session);
  }

  private restore(): LoginResponse | null {
    const stored = sessionStorage.getItem(STORAGE_KEY);
    return stored ? JSON.parse(stored) : null;
  }
}
