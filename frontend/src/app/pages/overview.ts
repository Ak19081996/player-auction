import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { crestUrl, day, money, plural } from '../core/format';
import { LeagueStore } from '../core/league-store';
import { isComplete, isStarted, pool, sales } from '../core/rules';

@Component({
  selector: 'app-overview',
  imports: [RouterLink],
  template: `
    <main>
      <section class="hero">
        <div class="wrap spread end">
          <div class="row"><img class="logo" [src]="crest()" alt="" /><div><h1 class="huge">{{ l().name }}</h1><p>{{ l().venue || 'Ground not set' }}</p></div></div>
          <a class="btn main big" [routerLink]="['..', next()[1]]">{{ next()[0] }}</a>
        </div>
      </section>
      <div class="wrap columns">
        <section class="card wide">
          @for (s of steps(); track s.name) {
            <div class="step"><div class="grow"><h2>{{ s.name }}</h2><p class="muted">{{ s.detail }}</p></div><a class="btn" [routerLink]="['..', s.tab]">{{ s.action }}</a></div>
          }
        </section>
        <section class="card panel tight">
          <div class="spread"><h2>League details</h2><a class="btn" routerLink="../edit">Edit</a></div>
          <dl class="pairs">@for (d of details(); track d[0]) {<div><dt>{{ d[0] }}</dt><dd>{{ d[1] }}</dd></div>}</dl>
        </section>
      </div>
    </main>
  `,
})
export class Overview {
  private readonly store = inject(LeagueStore);
  protected readonly l = () => this.store.league();
  protected readonly crest = computed(() => crestUrl(this.l()));
  protected readonly next = computed(() => {
    const l = this.l();
    if (isComplete(l)) return ['View squads', 'squads'];
    if (isStarted(l)) return ['Continue auction', 'auction'];
    return l.players.length ? ['Set up auction', 'setup'] : ['Register players', 'players'];
  });
  protected readonly steps = computed(() => {
    const l = this.l(), sold = sales(l), spent = sold.reduce((sum, r) => sum + r.price, 0);
    return [
      { name: 'Players', tab: 'players', action: l.players.length ? 'View players' : 'Register players',
        detail: l.players.length ? `${plural(l.players.length, 'player')} registered` : 'No players registered yet' },
      { name: 'Teams and setup', tab: 'setup', action: l.teams.length ? 'Open setup' : 'Add teams',
        detail: l.teams.length ? `${plural(l.teams.length, 'team')}, ${money(l.purse)} purse each` : 'No teams added yet' },
      { name: 'Auction', tab: 'auction', action: 'Open auction',
        detail: isStarted(l) ? `${sold.length} sold, ${pool(l).length} to go` : `Not started. Planned for ${day(l.auctionDate, 'a date to be set')}` },
      { name: 'Squads', tab: 'squads', action: 'View squads', detail: sold.length ? `${money(spent)} spent so far` : 'Filled as players are sold' },
    ];
  });
  protected readonly details = computed(() => {
    const l = this.l();
    return [['Season', l.season], ['Format', l.format], ['Auction date', day(l.auctionDate)], ['First match', day(l.startDate)],
      ['Organiser', l.organiser || 'Not set'], ['Phone', l.phone || 'Not set']];
  });
}
