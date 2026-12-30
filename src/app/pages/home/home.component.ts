import { SessionService } from '../../services/session.service';
import { Component, ElementRef, ViewChild, OnDestroy, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { faLink } from '@fortawesome/free-solid-svg-icons';
import { select, Store } from '@ngrx/store';
import { Subscription } from 'rxjs';
import { LinkService } from 'src/app/services/link.service';
import { invokeCreateLinkAPI } from 'src/app/store/link.action';
import { selectLink } from 'src/app/store/link.selector';

@Component({
  selector: 'app-home',
  templateUrl: './home.component.html',
  styleUrls: ['./home.component.scss']
})
export class HomeComponent implements OnInit, OnDestroy {

  constructor(
    public session: SessionService,
    private router: Router,
    private store: Store,
    private linkService: LinkService) { }

  faLink = faLink;
  @ViewChild("login") login!: ElementRef<HTMLDialogElement>;
  closeLogin = () => this.login.nativeElement.close();

  creating = false;
  longUrl = '';
  errorTextMessage = '';

  subscription!: Subscription;

  link$ = this.store.pipe(select(selectLink));

  ngOnInit(): void {
    this.session.restore();
    this.subscription = this.link$.subscribe({
      next: async ({data, error}) => {

        this.creating = false;
        if (error){
          const errorMessage = error.error;
          if (errorMessage) this.errorTextMessage = errorMessage;
          else this.errorTextMessage = 'Invalid URL.'
          return;
        }

        if (data){
          this.linkService.changeShortenData(data);
          await this.router.navigateByUrl('/app/shorten');
        }
      },
      error: (errors) => {
        this.creating = false;
        this.errorTextMessage = 'Something went wrong.';
        console.log(errors);
      }
    });
  }

  ngOnDestroy(): void {
    this.subscription?.unsubscribe();
  }


  submitUrl(): void {
    if (this.creating) return;
    this.creating = true;
    this.errorTextMessage = '';
    this.store.dispatch(invokeCreateLinkAPI({data: {url: this.longUrl}}));
  }
}
