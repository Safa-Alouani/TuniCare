export interface Provider {
  id: string;
  displayName: string;
  category: string;
}

export interface Evaluation {
  id: string;
  appointmentId: string;
  patientId: string;
  providerId: string;
  rating: number;
  comment: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ProviderRating {
  averageRating: number;
  totalReviews: number;
}

/** Rendez-vous terminé que le patient peut encore évaluer. */
export interface PendingAppointment {
  appointmentId: string;
  providerId: string;
}

export interface ReviewInput {
  rating: number;
  comment: string;
}

const CATEGORY_LABELS: Record<string, string> = {
  DOCTOR: 'Médecin',
  NURSE: 'Infirmier',
  CLINIC: 'Clinique',
  HOSPITAL: 'Hôpital',
  LABORATORY: 'Laboratoire',
  PHARMACY: 'Pharmacie',
  RADIOLOGY_CENTER: 'Centre de radiologie',
  DENTAL_CENTER: 'Centre dentaire',
};

export function categoryLabel(category: string): string {
  return CATEGORY_LABELS[category] ?? 'Professionnel de santé';
}
