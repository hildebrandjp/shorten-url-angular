import { Link } from '../interfaces/link';
import { Injectable } from '@angular/core';
import {
  Router, Resolve,
  RouterStateSnapshot,
  ActivatedRouteSnapshot
} from '@angular/router';
import { Observable, of } from 'rxjs';
import { LinkService } from '../services/link.service';

@Injectable({
  providedIn: 'root'
})
export class LinkResolver implements Resolve<Link | null> {

  constructor(private linkService:LinkService) {}

  resolve(route: ActivatedRouteSnapshot, state: RouterStateSnapshot): Observable<Link | null> {
    return this.linkService.shortenData$;
  }

}
