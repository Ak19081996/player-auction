import { Component, OnDestroy, OnInit, computed, effect, inject, input } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { messageOf } from '../core/api';
import { crestUrl } from '../core/format';
import { LeagueStore } from '../core/league-store';

const POLL_MS = 4000;

/** The frame around an open league: its name, its tabs, and the page for the current tab. */
@Component({
  selector: 'app-league-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  providers: [LeagueStore],
  template: `
    @if (store.current(); as l) {
      <header class="top"><div>
        <img class="crest" [src]="crest()" alt="" />
        <div class="title"><b>{{ l.name }}</b><span>Season {{ l.season }}</span></div>
        <a class="btn push" routerLink="/">All leagues</a>
      </div></header>
      <nav aria-label="League" class="tabs">
        @for (t of tabs; track t[0]) {
          <a [routerLink]="t[0]" routerLinkActive="on" ariaCurrentWhenActive="page">{{ t[1] }}</a>
        }
      </nav>
      @if (store.error()) {
        <div role="alert" class="banner"><span>{{ store.error() }}</span><button type="button" class="link" (click)="store.error.set('')">Dismiss</button></div>
      }
      <router-outlet />
    } @else {
      <div class="center">
        <p>{{ store.error() || 'Loading…' }}</p>
        @if (store.error()) {
          <a class="btn" routerLink="/">All leagues</a>
        }
      </div>
    }
  `,
})
export class LeagueShell implements OnInit, OnDestroy {
  protected readonly store = inject(LeagueStore);
  private readonly router = inject(Router);
  private readonly title = inject(Title);
  readonly id = input.required<string>();
  protected readonly crest = computed(() => crestUrl(this.store.current()!));
  protected readonly tabs = [['overview', 'Overview'], ['players', 'Players'], ['setup', 'Teams and setup'], ['auction', 'Auction'], ['squads', 'Squads']];
  private timer = 0;
  private readonly check = () => {
    if (!document.hidden && !this.store.paused) this.store.refresh().catch(() => undefined);
  };

  constructor() {
    effect(() => {
      const l = this.store.current();
      this.title.setTitle(l ? `${l.name} – Player auction` : 'Player auction');
    });
  }

  ngOnInit(): void {
    this.store.open(this.id()).catch((e) => this.store.error.set(messageOf(e)));
    // Other devices may be running the same auction, so keep looking while it is on screen.
    this.timer = window.setInterval(() => { if (/\/(auction|squads)$/.test(this.router.url)) this.check(); }, POLL_MS);
    document.addEventListener('visibilitychange', this.check);
  }

  ngOnDestroy(): void {
    clearInterval(this.timer);
    document.removeEventListener('visibilitychange', this.check);
    this.title.setTitle('Player auction');
  }
}
