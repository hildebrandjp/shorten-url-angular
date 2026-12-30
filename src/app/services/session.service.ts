import { HttpClient, HttpErrorResponse, HttpStatusCode } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { finalize, switchMap, tap } from 'rxjs';

export const API_ROOT = '/api/version1';
const AUTH = API_ROOT + '/auth';

interface Account {
  username: string;
}

@Injectable({ providedIn: 'root' })
export class SessionService {
  account?: Account;
  pending = false;
  message = '';

  constructor(private http: HttpClient) {}

  signup(username: string, password: string) {
    return this.http.get<void>(AUTH + '/csrf').pipe(
      switchMap(() => this.http.post<Account>(AUTH + '/signup', { username, password })),
      tap(account => {
        this.message = '';
        this.account = account;
      })
    );
  }

  restore(): void {
    this.pending = true;
    this.http.get<void>(AUTH + '/csrf').pipe(
      switchMap(() => this.http.get<Account>(AUTH + '/session')),
      finalize(() => this.pending = false)
    ).subscribe({
      next: account => this.account = account,
      error: (error: HttpErrorResponse) => {
        this.account = undefined;
        if (error.status !== HttpStatusCode.Unauthorized) this.message = 'Unable to reach the server.';
      }
    });
  }

  login(username: string, password: string, onSuccess?: () => void): void {
    this.pending = true;
    this.message = '';
    this.http.get<void>(AUTH + '/csrf').pipe(
      switchMap(() => this.http.post<Account>(AUTH + '/login', { username, password })),
      finalize(() => this.pending = false)
    ).subscribe({
      next: account => { this.account = account; onSuccess?.(); },
      error: () => this.message = 'Sign-in failed. Check your credentials and try again.'
    });
  }

  logout(): void {
    this.pending = true;
    this.http.post<void>(AUTH + '/logout', null).pipe(
      finalize(() => this.pending = false)
    ).subscribe({
      next: () => this.account = undefined,
      error: () => this.restore()
    });
  }
}
