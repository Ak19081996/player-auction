import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api, messageOf } from '../core/api';
import { crestUrl, day } from '../core/format';
import { LeagueSummary } from '../core/models';
import { SessionStore } from '../core/session';
import { TopBar } from '../shared/ui';

@Component({
  selector: 'app-leagues',
  imports: [RouterLink, TopBar],
  template: `
    <app-top-bar>
      <span class="who">{{ session.current()?.email }}</span>
      <button type="button" class="btn" (click)="session.signOut()">Sign out</button>
    </app-top-bar>
    <main>
      <section class="hero">
        <div class="wrap spread end">
          <div>
            <h1 class="huge">Your leagues</h1>
            <p>Players, teams and the auction are kept separately for each league.</p>
          </div>
          <a class="btn main big" routerLink="/leagues/new">Register a league</a>
        </div>
      </section>
      <section class="wrap">
        @if (error()) {
          <p role="alert" class="alert">{{ error() }}</p>
          <button type="button" class="btn" (click)="load()">Try again</button>
        } @else if (leagues(); as list) {
          @if (list.length) {
            <div class="card scroll">
              <table style="min-width: 860px">
                <thead><tr><th style="width: 32%">League</th><th style="width: 19%">Ground</th><th>Players</th><th>Teams</th><th>Auction date</th><th style="width: 19%">Status</th></tr></thead>
                <tbody>
                  @for (l of list; track l.id) {
                    <tr>
                      <th scope="row">
                        <a class="league-link" [routerLink]="['/leagues', l.id, 'overview']">
                          <img [src]="crest(l)" alt="" /><span><span class="name">{{ l.name }}</span><span class="muted small">Season {{ l.season }}, {{ l.format }}</span></span>
                        </a>
                      </th>
                      <td>{{ l.venue || 'Not set' }}</td><td>{{ l.players }}</td><td>{{ l.teams }}</td><td>{{ day(l.auctionDate) }}</td>
                      <td class="status" [class.muted]="l.status === 'Auction complete'">{{ l.status }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          } @else {
            <div class="card empty"><h2>No leagues yet</h2><p class="muted">Register your first league to add its players and teams.</p></div>
          }
        } @else {
          <p class="muted">Loading…</p>
        }
      </section>
    </main>
  `,
})
export class Leagues {
  private readonly api = inject(Api);
  protected readonly session = inject(SessionStore);
  protected readonly leagues = signal<LeagueSummary[] | null>(null);
  protected readonly error = signal('');
  protected readonly crest = crestUrl;
  protected readonly day = day;

  constructor() {
    this.load();
  }

  protected load(): void {
    this.error.set('');
    this.api.send<LeagueSummary[]>('GET', '/leagues').then((l) => this.leagues.set(l), (e) => this.error.set(messageOf(e)));
  }
}
