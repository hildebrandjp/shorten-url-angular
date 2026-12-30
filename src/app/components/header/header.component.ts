import { Component } from '@angular/core';
import { Store } from '@ngrx/store';
import { resetLinkData } from '../../store/link.action';

@Component({
  selector: 'app-header',
  templateUrl: './header.component.html',
  styleUrls: ['./header.component.scss']
})
export class HeaderComponent {


  constructor(private store: Store) { }


  reset() {
    this.store.dispatch(
      resetLinkData({reset: true})
    );
  }

}
