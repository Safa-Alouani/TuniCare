import { HttpErrorResponse } from '@angular/common/http';

/** Point d'entrée unique du backend : l'API Gateway. */
export const API_URL = 'http://localhost:9000';

/** Message à afficher à l'utilisateur pour une erreur renvoyée par le backend. */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return "Le serveur ne répond pas. Vérifiez que l'API Gateway est démarrée.";
    }
    // Evaluation-Service répond au format ProblemDetail
    if (typeof error.error?.detail === 'string') {
      return error.error.detail;
    }
    if (error.status === 503) {
      return 'Service momentanément indisponible. Réessayez dans un instant.';
    }
  }
  return 'Une erreur est survenue. Réessayez.';
}
