import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { Subscription } from 'rxjs';
import { LinkService } from '../../services/link.service';

@Component({
  selector: 'app-redirect',
  templateUrl: './redirect.component.html',
  styleUrls: ['./redirect.component.scss']
})
export class RedirectComponent implements OnInit, OnDestroy {
  private lookup?: Subscription;

  constructor(private router: Router, private links: LinkService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.lookup = this.links.getLink(this.route.snapshot.paramMap.get('id')).subscribe(({data}) => {
      if (data && /^https?:\/\//i.test(data.longUrl)) {
        window.location.replace(data.longUrl);
      } else {
        this.router.navigateByUrl('/error/404', {skipLocationChange: true});
      }
    });
  }

  ngOnDestroy(): void {
    this.lookup?.unsubscribe();
  }
}
