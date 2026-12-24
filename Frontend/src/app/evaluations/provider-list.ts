import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of, switchMap } from 'rxjs';
import { errorMessage } from '../api';
import { EvaluationApi } from './evaluation-api';
import { Provider, ProviderRating, categoryLabel } from './evaluation.model';
import { Stars } from './stars';

interface RatedProvider extends Provider {
  /** null si Evaluation-Service ne répond pas. */
  rating: ProviderRating | null;
}

@Component({
  imports: [DecimalPipe, RouterLink, Stars],
  selector: 'app-provider-list',
  styles: `
    .search {
      margin: 1.5rem 0 1rem;
      max-width: 24rem;
    }
    .name {
      font-weight: 600;
    }
  `,
  template: `
    <h1>Médecins et avis</h1>
    <p class="muted">Consultez les notes laissées par les patients.</p>

    @if (error()) {
      <p class="message error" role="alert">{{ error() }}</p>
    }
    @if (providers(); as all) {
      <div class="search">
        <label for="search">Rechercher par nom</label>
        <input id="search" type="search" (input)="search.set($any($event.target).value)" />
      </div>
      <ul class="list">
        @for (provider of filtered(); track provider.id) {
          <li class="card row">
            <div>
              <a class="name" [routerLink]="['/medecins', provider.id]">{{
                provider.displayName
              }}</a>
              <div class="muted">{{ categoryLabel(provider.category) }}</div>
            </div>
            @if (provider.rating; as rating) {
              @if (rating.totalReviews) {
                <div>
                  <app-stars [value]="rating.averageRating" />
                  <strong> {{ rating.averageRating | number: '1.1-1' }}</strong>
                  <span class="muted"> ({{ rating.totalReviews }} avis)</span>
                </div>
              } @else {
                <span class="muted">Aucun avis</span>
              }
            } @else {
              <span class="muted">Note indisponible</span>
            }
          </li>
        } @empty {
          <li class="muted">
            {{
              all.length ? 'Aucun professionnel ne correspond.' : 'Aucun professionnel enregistré.'
            }}
          </li>
        }
      </ul>
    } @else if (!error()) {
      <p class="muted" role="status">Chargement…</p>
    }
  `,
})
export class ProviderList {
  private readonly api = inject(EvaluationApi);

  protected readonly categoryLabel = categoryLabel;
  protected readonly error = signal('');
  protected readonly search = signal('');
  protected readonly providers = toSignal(this.load());
  protected readonly filtered = computed(() => {
    const term = this.search().trim().toLowerCase();
    return this.providers()?.filter((p) => p.displayName.toLowerCase().includes(term)) ?? [];
  });

  private load() {
    return this.api.providers().pipe(
      switchMap((providers) =>
        providers.length ? forkJoin(providers.map((p) => this.withRating(p))) : of([]),
      ),
      catchError((error) => {
        this.error.set(errorMessage(error));
        return of(undefined);
      }),
    );
  }

  private withRating(provider: Provider) {
    return this.api.rating(provider.id).pipe(
      catchError(() => of(null)),
      map((rating): RatedProvider => ({ ...provider, rating })),
    );
  }
}
