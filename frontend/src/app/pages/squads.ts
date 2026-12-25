import { Component, computed, inject, signal } from '@angular/core';
import { money, plural } from '../core/format';
import { LeagueStore } from '../core/league-store';
import { isStarted, pool, sales } from '../core/rules';
import { PlayerLine, TeamCard } from '../shared/ui';

@Component({
  selector: 'app-squads',
  imports: [PlayerLine, TeamCard],
  template: `
    <main><div class="wrap stack">
      <div class="spread">
        <div><h1>Squads</h1><p class="muted">{{ summary() }}</p></div>
        <div class="row">
          @if (started() && toGo()) {
            <button type="button" class="btn go" (click)="store.go('auction')">Continue auction</button>
          } @else if (started() && left().length) {
            <button type="button" class="btn go" [disabled]="busy()" (click)="again()">Auction {{ left().length === 1 ? 'this player' : 'these ' + left().length }} again</button>
          }
          <button type="button" class="btn" [disabled]="busy() || !started()" (click)="undo()">Undo last result</button>
        </div>
      </div>
      <div class="squads">
        @for (t of l().teams; track t.id) {
          <app-team-card photos [league]="l()" [team]="t" />
        } @empty {
          <p class="muted">No teams yet.</p>
        }
      </div>
      @if (left().length) {
        <section class="card">
          <div class="card-head"><h2>Not picked</h2></div>
          @for (p of left(); track p.id) {
            <app-player-line photo [player]="p">Base {{ money(p.basePrice) }}</app-player-line>
          }
        </section>
      }
    </div></main>
  `,
})
export class Squads {
  protected readonly store = inject(LeagueStore);
  protected readonly l = () => this.store.league();
  protected readonly busy = signal(false);
  protected readonly money = money;
  protected readonly started = computed(() => isStarted(this.l()));
  protected readonly toGo = computed(() => pool(this.l()).length);
  protected readonly left = computed(() => {
    const sold = new Set(sales(this.l()).map((r) => r.player));
    return this.l().players.filter((p) => !sold.has(p.id));
  });
  protected readonly summary = computed(() => {
    const sold = sales(this.l());
    return sold.length ? `${plural(sold.length, 'player')} sold for ${money(sold.reduce((sum, r) => sum + r.price, 0))} in total.` : 'No players sold yet.';
  });

  protected async again(): Promise<void> {
    this.busy.set(true);
    if (await this.store.send('POST', '/auction/again')) this.store.startWheel();
    this.busy.set(false);
  }

  protected async undo(): Promise<void> {
    this.busy.set(true);
    await this.store.undo();
    this.busy.set(false);
  }
}
