import { Component, OnInit, input, output } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ReviewInput } from './evaluation.model';

const LABELS = ['Très mauvais', 'Mauvais', 'Moyen', 'Bien', 'Excellent'];
let nextId = 0;

/** Formulaire de note et de commentaire, pour créer ou modifier un avis. */
@Component({
  imports: [ReactiveFormsModule],
  selector: 'app-review-form',
  styles: `
    form {
      display: grid;
      gap: 1rem;
      margin-top: 0.75rem;
    }
    fieldset {
      border: 0;
      margin: 0;
      padding: 0;
    }
    legend {
      font-weight: 600;
      padding: 0;
    }
    .choices {
      align-items: center;
      display: flex;
    }
    .choices label {
      color: #b9cdd3;
      cursor: pointer;
      font-size: 2rem;
      line-height: 1;
      margin: 0;
      padding-right: 0.25rem;
    }
    .choices label.on {
      color: var(--star);
    }
    .choices input {
      opacity: 0;
      position: absolute;
    }
    .choices input:focus-visible + label {
      outline: 3px solid var(--teal);
    }
    .actions {
      margin: 0;
    }
  `,
  template: `
    <form [formGroup]="form" (ngSubmit)="submit()">
      <fieldset>
        <legend>Votre note</legend>
        <div class="choices">
          @for (label of labels; track label) {
            <input
              type="radio"
              formControlName="rating"
              [id]="id + '-' + ($index + 1)"
              [value]="$index + 1"
              [attr.aria-label]="$index + 1 + ' sur 5, ' + label"
            />
            <label
              [for]="id + '-' + ($index + 1)"
              [class.on]="$index < form.controls.rating.value"
              aria-hidden="true"
              >★</label
            >
          }
          <span class="muted">{{ labels[form.controls.rating.value - 1] }}</span>
        </div>
      </fieldset>
      <div>
        <label [for]="id + '-comment'">Votre commentaire (facultatif)</label>
        <textarea
          [id]="id + '-comment'"
          rows="3"
          maxlength="1000"
          formControlName="comment"
        ></textarea>
      </div>
      <div class="actions">
        <button class="button" [disabled]="form.invalid || saving()">{{ submitLabel() }}</button>
        <button class="button secondary" type="button" (click)="cancelled.emit()">Annuler</button>
      </div>
    </form>
  `,
})
export class ReviewForm implements OnInit {
  readonly initial = input<ReviewInput>({ rating: 0, comment: '' });
  readonly submitLabel = input("Publier l'avis");
  readonly saving = input(false);
  readonly submitted = output<ReviewInput>();
  readonly cancelled = output<void>();

  protected readonly id = `review-${nextId++}`;
  protected readonly labels = LABELS;
  protected readonly form = new FormGroup({
    rating: new FormControl(0, { nonNullable: true, validators: Validators.min(1) }),
    comment: new FormControl('', { nonNullable: true }),
  });

  ngOnInit(): void {
    this.form.setValue(this.initial());
  }

  protected submit(): void {
    const { rating, comment } = this.form.getRawValue();
    this.submitted.emit({ rating, comment: comment.trim() });
  }
}
