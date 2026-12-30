import { Component, OnDestroy } from '@angular/core';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { Subscription } from 'rxjs';
import { SessionService } from '../../services/session.service';

@Component({
  selector: 'app-signup',
  templateUrl: './signup.component.html'
})
export class SignupComponent implements OnDestroy {
  pending = false;
  message = '';
  private request?: Subscription;

  constructor(private session: SessionService, private router: Router) {}

  register(username: string, password: string): void {
    if (this.pending) return;
    if (new TextEncoder().encode(password).length > 72) {
      this.message = 'Use a shorter password. The limit is 72 UTF-8 bytes.';
      return;
    }
    this.pending = true;
    this.message = '';
    this.request = this.session.signup(username, password).subscribe({
      next: () => this.router.navigateByUrl('/', { replaceUrl: true }),
      error: (error: HttpErrorResponse) => {
        this.pending = false;
        switch (error.status) {
          case 409: this.message = 'That username is taken. Try another one.'; break;
          case 400: this.message = 'Check the username and password requirements.'; break;
          case 429: this.message = 'Too many attempts. Please wait a minute and try again.'; break;
          default: this.message = 'Unable to create your account. Please try again.';
        }
      }
    });
  }

  ngOnDestroy(): void {
    this.request?.unsubscribe();
  }
}
