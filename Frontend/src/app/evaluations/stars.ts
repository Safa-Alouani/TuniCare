import { Component, computed, input } from '@angular/core';

/** Affiche une note sur 5 ; les moyennes remplissent une étoile partiellement. */
@Component({
  selector: 'app-stars',
  host: { role: 'img', '[attr.aria-label]': 'label()' },
  styles: `
    :host {
      display: inline-block;
      font-size: 1.15rem;
      line-height: 1;
      position: relative;
      white-space: nowrap;
    }
    .empty {
      color: #b9cdd3;
    }
    .full {
      color: var(--star);
      inset: 0 auto 0 0;
      overflow: hidden;
      position: absolute;
    }
  `,
  template: `<span class="empty">★★★★★</span
    ><span class="full" [style.width.%]="value() * 20">★★★★★</span>`,
})
export class Stars {
  readonly value = input.required<number>();
  protected readonly label = computed(() => `${this.value().toLocaleString('fr')} sur 5`);
}
