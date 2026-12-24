import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { errorMessage } from '../api';
import { Session } from '../auth/session';
import { EvaluationApi } from './evaluation-api';
import {
  Evaluation,
  PendingAppointment,
  Provider,
  ProviderRating,
  ReviewInput,
  categoryLabel,
} from './evaluation.model';
import { ReviewForm } from './review-form';
import { Stars } from './stars';

@Component({
  imports: [DatePipe, DecimalPipe, RouterLink, ReviewForm, Stars],
  selector: 'app-provider-reviews',
  styles: `
    .summary {
      display: grid;
      gap: 1rem 2.5rem;
      grid-template-columns: auto minmax(12rem, 22rem);
      justify-content: start;
      margin: 1.5rem 0;
    }
    .average {
      font-size: 2.5rem;
      font-weight: 700;
      line-height: 1.1;
    }
    .bars {
      display: grid;
      gap: 0.25rem;
      list-style: none;
      margin: 0;
      padding: 0;
    }
    .bars li {
      align-items: center;
      display: grid;
      gap: 0.5rem;
      grid-template-columns: 2rem 1fr 1.5rem;
    }
    .track {
      background: var(--sky);
      border-radius: 4px;
      height: 0.6rem;
      overflow: hidden;
    }
    .fill {
      background: var(--star);
      height: 100%;
    }
    @media (max-width: 36rem) {
      .summary {
        grid-template-columns: 1fr;
      }
    }
  `,
  template: `
    <p><a routerLink="/medecins">← Tous les médecins</a></p>

    @if (provider(); as provider) {
      <h1>{{ provider.displayName }}</h1>
      <p class="muted">{{ categoryLabel(provider.category) }}</p>
    }
    @if (error()) {
      <p class="message error" role="alert">{{ error() }}</p>
    }
    @if (success()) {
      <p class="message success" role="status">{{ success() }}</p>
    }

    @if (rating(); as rating) {
      @if (rating.totalReviews) {
        <section class="card summary" aria-label="Résumé des notes">
          <div>
            <div class="average">{{ rating.averageRating | number: '1.1-1' }}</div>
            <app-stars [value]="rating.averageRating" />
            <div class="muted">{{ rating.totalReviews }} avis</div>
          </div>
          <ul class="bars">
            @for (bar of distribution(); track bar.stars) {
              <li>
                <span>{{ bar.stars }} ★</span>
                <span class="track"
                  ><span class="fill" [style.width.%]="bar.percent" style="display: block"></span
                ></span>
                <span class="muted">{{ bar.count }}</span>
              </li>
            }
          </ul>
        </section>
      }

      @if (pending(); as appointment) {
        <section class="card">
          <strong>Votre rendez-vous est terminé. Donnez votre avis.</strong>
          @if (writing()) {
            <app-review-form
              [saving]="saving()"
              (submitted)="publish(appointment, $event)"
              (cancelled)="writing.set(false)"
            />
          } @else {
            <div class="actions">
              <button class="button" type="button" (click)="startWriting()">Écrire un avis</button>
            </div>
          }
        </section>
      } @else if (!session.user()) {
        <p class="muted">
          <a routerLink="/connexion" [queryParams]="{ retour: '/medecins/' + providerId() }"
            >Connectez-vous</a
          >
          pour donner votre avis après un rendez-vous.
        </p>
      } @else if (session.isPatient() && !hasOwnReview()) {
        <p class="muted">
          Vous pourrez donner votre avis après un rendez-vous terminé avec ce professionnel.
        </p>
      }

      <h2>Avis des patients</h2>
      <ul class="list">
        @for (review of reviews(); track review.id) {
          <li class="card">
            <div class="row">
              <span>
                <app-stars [value]="review.rating" />
                @if (isOwn(review)) {
                  <strong> Votre avis</strong> · <a routerLink="/mes-avis">Gérer</a>
                } @else {
                  <span class="muted"> Patient</span>
                }
              </span>
              <span class="muted">{{ review.createdAt | date: 'd MMMM y' }}</span>
            </div>
            @if (review.comment) {
              <p class="comment">{{ review.comment }}</p>
            }
          </li>
        } @empty {
          <li class="muted">Aucun avis pour le moment.</li>
        }
      </ul>
    } @else if (!error()) {
      <p class="muted" role="status">Chargement…</p>
    }
  `,
})
export class ProviderReviews implements OnInit {
  private readonly api = inject(EvaluationApi);
  protected readonly session = inject(Session);

  /** Identifiant du professionnel, lu dans l'URL. */
  readonly providerId = input.required<string>();

  protected readonly categoryLabel = categoryLabel;
  protected readonly provider = signal<Provider | null>(null);
  protected readonly rating = signal<ProviderRating | null>(null);
  protected readonly reviews = signal<Evaluation[]>([]);
  protected readonly pending = signal<PendingAppointment | null>(null);
  protected readonly writing = signal(false);
  protected readonly saving = signal(false);
  protected readonly error = signal('');
  protected readonly success = signal('');

  protected readonly hasOwnReview = computed(() => this.reviews().some((r) => this.isOwn(r)));
  protected readonly distribution = computed(() => {
    const reviews = this.reviews();
    return [5, 4, 3, 2, 1].map((stars) => {
      const count = reviews.filter((r) => r.rating === stars).length;
      return { stars, count, percent: reviews.length ? (count / reviews.length) * 100 : 0 };
    });
  });

  ngOnInit(): void {
    this.api.provider(this.providerId()).subscribe({
      next: (provider) => this.provider.set(provider),
      error: (error) =>
        this.error.set(
          error.status === 404 ? 'Ce professionnel de santé est introuvable.' : errorMessage(error),
        ),
    });
    this.loadReviews();
    if (this.session.token() && this.session.isPatient()) {
      this.api.pending().subscribe({
        next: (all) =>
          this.pending.set(all.find((a) => a.providerId === this.providerId()) ?? null),
        error: (error) => this.error.set(errorMessage(error)),
      });
    }
  }

  protected isOwn(review: Evaluation): boolean {
    return review.patientId === String(this.session.user()?.id);
  }

  protected startWriting(): void {
    this.success.set('');
    this.writing.set(true);
  }

  protected publish(appointment: PendingAppointment, review: ReviewInput): void {
    this.saving.set(true);
    this.error.set('');
    this.api.create(appointment.appointmentId, review).subscribe({
      next: () => {
        this.saving.set(false);
        this.writing.set(false);
        this.pending.set(null);
        this.success.set('Merci, votre avis est publié.');
        this.loadReviews();
      },
      error: (error) => {
        this.saving.set(false);
        this.error.set(errorMessage(error));
      },
    });
  }

  private loadReviews(): void {
    forkJoin({
      rating: this.api.rating(this.providerId()),
      reviews: this.api.byProvider(this.providerId()),
    }).subscribe({
      next: ({ rating, reviews }) => {
        this.reviews.set(reviews.sort((a, b) => b.createdAt.localeCompare(a.createdAt)));
        this.rating.set(rating);
      },
      error: (error) => this.error.set(errorMessage(error)),
    });
  }
}
