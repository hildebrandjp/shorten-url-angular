import { HttpClient, HttpErrorResponse, HttpStatusCode } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { BehaviorSubject, catchError, Observable, of } from 'rxjs';
import { Link } from '../interfaces/link';
import { ResponseLink } from '../interfaces/response-link';
import { API_ROOT, SessionService } from './session.service';

const SHORTEN = API_ROOT + '/shorten';

@Injectable({ providedIn: 'root' })
export class LinkService {
  draft = '';
  private readonly current = new BehaviorSubject<Link | null>(null);
  readonly shortenData$ = this.current.asObservable();

  constructor(private http: HttpClient, private session: SessionService) {}

  getLink(code: string | null): Observable<ResponseLink> {
    return this.http.get<ResponseLink>(SHORTEN, { params: { code: code ?? '' } })
      .pipe(catchError(() => this.failure('Link not found.')));
  }

  createLink(data: { url: string }): Observable<ResponseLink> {
    return this.http.post<ResponseLink>(SHORTEN, data).pipe(
      catchError((error: HttpErrorResponse) => {
        if ([HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden].includes(error.status)) {
          this.session.restore();
          return this.failure('Session expired. Please try again.');
        }
        return this.failure(error.status === HttpStatusCode.BadRequest
          ? 'Enter a valid HTTP or HTTPS URL.' : 'Could not create the link. Please try again.');
      })
    );
  }

  changeShortenData(data: Link): void {
    this.current.next(data);
  }

  private failure(message: string): Observable<ResponseLink> {
    return of({ data: undefined, success: false, error: { error: message } });
  }
}
