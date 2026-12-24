import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { errorMessage } from '../api';
import { Session } from '../auth/session';
import { EvaluationApi } from './evaluation-api';
import { Evaluation, PendingAppointment, ReviewInput } from './evaluation.model';
import { ReviewForm } from './review-form';
import { Stars } from './stars';

@Component({
  imports: [DatePipe, RouterLink, ReviewForm, Stars],
  selector: 'app-my-reviews',
  template: `
    <h1>Mes avis</h1>
    <p class="muted">Modifiez ou supprimez vos avis, et évaluez vos derniers rendez-vous.</p>

    @if (error()) {
      <p class="message error" role="alert">{{ error() }}</p>
    }
    @if (success()) {
      <p class="message success" role="status">{{ success() }}</p>
    }

    @if (reviews(); as reviews) {
      @if (pending().length) {
        <h2>À évaluer</h2>
        <ul class="list">
          @for (appointment of pending(); track appointment.appointmentId) {
            <li class="card row">
              <span>{{ name(appointment.providerId) }}</span>
              <a class="button" [routerLink]="['/medecins', appointment.providerId]"
                >Donner mon avis</a
              >
            </li>
          }
        </ul>
      }

      <h2>Avis publiés</h2>
      <ul class="list">
        @for (review of reviews; track review.id) {
          <li class="card">
            <div class="row">
              <a [routerLink]="['/medecins', review.providerId]">{{ name(review.providerId) }}</a>
              <span class="muted">{{ review.updatedAt | date: 'd MMMM y' }}</span>
            </div>
            @if (editing() === review.id) {
              <app-review-form
                [initial]="{ rating: review.rating, comment: review.comment ?? '' }"
                [saving]="saving()"
                submitLabel="Enregistrer"
                (submitted)="update(review, $event)"
                (cancelled)="editing.set(null)"
              />
            } @else {
              <app-stars [value]="review.rating" />
              @if (review.comment) {
                <p class="comment">{{ review.comment }}</p>
              }
              @if (deleting() === review.id) {
                <p>Supprimer définitivement cet avis ?</p>
                <div class="actions">
                  <button
                    class="button danger"
                    type="button"
                    [disabled]="saving()"
                    (click)="remove(review)"
                  >
                    Supprimer l'avis
                  </button>
                  <button class="button secondary" type="button" (click)="deleting.set(null)">
                    Annuler
                  </button>
                </div>
              } @else {
                <div class="actions">
                  <button class="button secondary" type="button" (click)="edit(review)">
                    Modifier
                  </button>
                  <button class="button danger" type="button" (click)="askDelete(review)">
                    Supprimer
                  </button>
                </div>
              }
            }
          </li>
        } @empty {
          <li class="muted">Vous n'avez pas encore publié d'avis.</li>
        }
      </ul>
    } @else if (!error()) {
      <p class="muted" role="status">Chargement…</p>
    }
  `,
})
export class MyReviews implements OnInit {
  private readonly api = inject(EvaluationApi);
  private readonly session = inject(Session);
  private names = new Map<string, string>();

  protected readonly reviews = signal<Evaluation[] | null>(null);
  protected readonly pending = signal<PendingAppointment[]>([]);
  protected readonly editing = signal<string | null>(null);
  protected readonly deleting = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly error = signal('');
  protected readonly success = signal('');

  ngOnInit(): void {
    this.load();
  }

  protected name(providerId: string): string {
    return this.names.get(providerId) ?? 'Professionnel de santé';
  }

  protected edit(review: Evaluation): void {
    this.reset();
    this.editing.set(review.id);
  }

  protected askDelete(review: Evaluation): void {
    this.reset();
    this.deleting.set(review.id);
  }

  protected update(review: Evaluation, changes: ReviewInput): void {
    this.saving.set(true);
    this.api.update(review.id, changes).subscribe({
      next: () => this.done('Votre avis est modifié.'),
      error: (error) => this.fail(error),
    });
  }

  protected remove(review: Evaluation): void {
    this.saving.set(true);
    this.api.delete(review.id).subscribe({
      next: () => this.done('Votre avis est supprimé.'),
      error: (error) => this.fail(error),
    });
  }

  private load(): void {
    forkJoin({
      reviews: this.api.byUser(this.session.user()!.id),
      pending: this.api.pending(),
      // Les avis restent consultables sans les noms si Provider-Service est arrêté
      providers: this.api.providers().pipe(catchError(() => of([]))),
    }).subscribe({
      next: ({ reviews, pending, providers }) => {
        this.names = new Map(providers.map((p) => [p.id, p.displayName]));
        this.pending.set(pending);
        this.reviews.set(reviews.sort((a, b) => b.updatedAt.localeCompare(a.updatedAt)));
      },
      error: (error) => this.error.set(errorMessage(error)),
    });
  }

  private reset(): void {
    this.error.set('');
    this.success.set('');
    this.editing.set(null);
    this.deleting.set(null);
  }

  private done(message: string): void {
    this.saving.set(false);
    this.reset();
    this.success.set(message);
    this.load();
  }

  private fail(error: unknown): void {
    this.saving.set(false);
    this.error.set(errorMessage(error));
  }
}
