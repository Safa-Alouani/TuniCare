import { Routes } from '@angular/router';
import { authGuard } from './auth/auth.guard';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'medecins' },
  {
    path: 'connexion',
    title: 'Connexion - TuniCare',
    loadComponent: () => import('./auth/login').then((m) => m.Login),
  },
  {
    path: 'medecins',
    title: 'Médecins et avis - TuniCare',
    loadComponent: () => import('./evaluations/provider-list').then((m) => m.ProviderList),
  },
  {
    path: 'medecins/:providerId',
    title: 'Avis des patients - TuniCare',
    loadComponent: () => import('./evaluations/provider-reviews').then((m) => m.ProviderReviews),
  },
  {
    path: 'mes-avis',
    title: 'Mes avis - TuniCare',
    canActivate: [authGuard],
    loadComponent: () => import('./evaluations/my-reviews').then((m) => m.MyReviews),
  },
  { path: '**', redirectTo: 'medecins' },
];
