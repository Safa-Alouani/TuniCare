import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { API_URL } from '../api';
import { authInterceptor } from '../auth/auth.interceptor';
import { Evaluation } from './evaluation.model';
import { MyReviews } from './my-reviews';
import { ProviderReviews } from './provider-reviews';

const REVIEW: Evaluation = {
  id: 'e1',
  appointmentId: 'rdv1',
  patientId: '1',
  providerId: 'p1',
  rating: 4,
  comment: 'Bien',
  createdAt: '2026-12-20T10:00:00Z',
  updatedAt: '2026-12-20T10:00:00Z',
};

function connect(expiresInMs: number): void {
  sessionStorage.setItem(
    'tunicare.session',
    JSON.stringify({
      accessToken: 'jwt',
      expiresAt: new Date(Date.now() + expiresInMs).toISOString(),
      user: { id: 1, firstName: 'Ali', lastName: 'Test', roles: ['ROLE_INSURED'] },
    }),
  );
}

describe('Evaluations', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
  });

  afterEach(() => http.verify());

  const respond = (method: string, path: string, body: unknown) => {
    const call = http.expectOne((r) => r.method === method && r.url === API_URL + path);
    call.flush(body as object);
    return call.request;
  };
  const click = (fixture: ComponentFixture<unknown>, label: string) => {
    const buttons = [...fixture.nativeElement.querySelectorAll('button')] as HTMLButtonElement[];
    buttons.find((b) => b.textContent!.trim() === label)!.click();
  };

  async function openProvider(pending: object[] | null) {
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ProviderReviews);
    fixture.componentRef.setInput('providerId', 'p1');
    fixture.detectChanges();
    respond('GET', '/api/providers/p1', { id: 'p1', displayName: 'Dr Test', category: 'DOCTOR' });
    respond('GET', '/api/evaluations/provider/p1/rating', { averageRating: 0, totalReviews: 0 });
    respond('GET', '/api/evaluations/provider/p1', []);
    if (pending) {
      respond('GET', '/api/evaluations/pending', pending);
    }
    await fixture.whenStable();
    return fixture;
  }

  it('publishes a review for the completed appointment', async () => {
    connect(60_000);
    const fixture = await openProvider([{ appointmentId: 'rdv1', providerId: 'p1' }]);
    click(fixture, 'Écrire un avis');
    await fixture.whenStable();
    fixture.nativeElement.querySelectorAll('input[type=radio]')[4].click();
    await fixture.whenStable();
    click(fixture, "Publier l'avis");

    const request = respond('POST', '/api/evaluations', REVIEW);
    expect(request.body).toEqual({ appointmentId: 'rdv1', rating: 5, comment: '' });
    expect(request.headers.get('Authorization')).toBe('Bearer jwt');
    respond('GET', '/api/evaluations/provider/p1/rating', { averageRating: 5, totalReviews: 1 });
    respond('GET', '/api/evaluations/provider/p1', [REVIEW]);
    await fixture.whenStable();
    expect(fixture.nativeElement.textContent).toContain('Votre avis');
  });

  it('does not offer the form without a completed appointment', async () => {
    connect(60_000);
    const fixture = await openProvider([]);
    expect(fixture.nativeElement.textContent).not.toContain('Écrire un avis');
  });

  it('treats an expired session as disconnected', async () => {
    connect(-1);
    const fixture = await openProvider(null);
    expect(fixture.nativeElement.textContent).toContain('Connectez-vous');
  });

  it('asks for confirmation before deleting a review', async () => {
    connect(60_000);
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(MyReviews);
    fixture.detectChanges();
    const load = (reviews: Evaluation[]) => {
      respond('GET', '/api/evaluations/user/1', reviews);
      respond('GET', '/api/evaluations/pending', []);
      respond('GET', '/api/providers', []);
    };
    load([REVIEW]);
    await fixture.whenStable();
    click(fixture, 'Supprimer');
    await fixture.whenStable();
    click(fixture, "Supprimer l'avis");
    respond('DELETE', '/api/evaluations/e1', null);
    load([]);
    await fixture.whenStable();
    expect(fixture.nativeElement.textContent).toContain('Votre avis est supprimé.');
  });

  it('returns to the login page when the backend refuses the token', () => {
    connect(60_000);
    http = TestBed.inject(HttpTestingController);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    TestBed.createComponent(MyReviews).detectChanges();
    http
      .expectOne(API_URL + '/api/evaluations/user/1')
      .flush(null, { status: 401, statusText: 'Unauthorized' });
    http.match(() => true);
    expect(navigate).toHaveBeenCalledWith(['/connexion'], expect.anything());
    expect(sessionStorage.getItem('tunicare.session')).toBeNull();
  });
});
