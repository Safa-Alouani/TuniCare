import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { errorMessage } from '../api';
import { Session } from './session';

@Component({
  imports: [ReactiveFormsModule],
  selector: 'app-login',
  styles: `
    form {
      display: grid;
      gap: 1rem;
      margin-top: 1.5rem;
      max-width: 24rem;
    }
  `,
  template: `
    <h1>Connexion</h1>
    <p class="muted">Connectez-vous pour donner et gérer vos avis.</p>

    <form class="card" [formGroup]="form" (ngSubmit)="submit()">
      <div>
        <label for="email">Email</label>
        <input id="email" type="email" autocomplete="username" formControlName="email" />
      </div>
      <div>
        <label for="password">Mot de passe</label>
        <input
          id="password"
          type="password"
          autocomplete="current-password"
          formControlName="password"
        />
      </div>
      @if (error()) {
        <p class="message error" role="alert">{{ error() }}</p>
      }
      <button class="button" [disabled]="form.invalid || loading()">Se connecter</button>
    </form>
  `,
})
export class Login {
  private readonly session = inject(Session);
  private readonly router = inject(Router);

  /** Page à rouvrir après la connexion (paramètre d'URL). */
  readonly retour = input<string>();

  protected readonly loading = signal(false);
  protected readonly error = signal('');
  protected readonly form = new FormGroup({
    email: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.email],
    }),
    password: new FormControl('', { nonNullable: true, validators: Validators.required }),
  });

  protected submit(): void {
    const { email, password } = this.form.getRawValue();
    this.loading.set(true);
    this.error.set('');
    this.session.login(email, password).subscribe({
      next: () => this.router.navigateByUrl(this.retour() ?? '/medecins'),
      error: (error: HttpErrorResponse) => {
        this.loading.set(false);
        this.error.set(
          error.status === 401
            ? 'Email ou mot de passe incorrect, ou compte non activé.'
            : errorMessage(error),
        );
      },
    });
  }
}
