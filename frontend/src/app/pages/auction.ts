import { Component, OnDestroy, computed, effect, inject, signal, untracked } from '@angular/core';
import { money, photoUrl, plural } from '../core/format';
import { LeagueStore } from '../core/league-store';
import { League } from '../core/models';
import { bidProblem, isBusy, isReady, isStarted, pool, sales, tally } from '../core/rules';
import { NumberInput } from '../shared/number-input';
import { Badge, FileButton, TeamCard } from '../shared/ui';
import { Wheel } from '../shared/wheel';

const wait = (ms: number) => new Promise((done) => setTimeout(done, ms));

@Component({
  selector: 'app-auction',
  imports: [Badge, FileButton, NumberInput, TeamCard, Wheel],
  templateUrl: './auction.html',
})
export class Auction implements OnDestroy {
  protected readonly store = inject(LeagueStore);
  protected readonly l = () => this.store.league();
  protected readonly busy = signal(false);
  protected readonly steps = [500, 1000, 5000];
  protected readonly money = money;
  protected readonly photo = photoUrl;

  /** While the wheel turns: the numbers that were on it, and the one it stops at. */
  protected readonly spinning = signal<{ numbers: number[]; no: number; landed: boolean } | null>(null);
  protected readonly turn = signal(0);
  /** The sold player whose result has been left behind for the next spin. */
  private readonly dismissed = signal<string | null>(null);
  private held: League | null = null;
  private gone = false;

  protected readonly waiting = computed(() => pool(this.l()));
  protected readonly view = computed(() => {
    const l = this.l();
    if (this.spinning() || l.stage === 'WHEEL' || (l.stage === 'SOLD' && l.picked === this.dismissed())) return 'WHEEL';
    return l.stage;
  });
  protected readonly numbers = computed(() => this.spinning()?.numbers ?? this.waiting().map((p) => this.numberOf(p.id)));
  protected readonly heading = computed(() => {
    const n = this.numbers().length;
    return n === 1 ? 'Last player on the wheel' : `${plural(n, 'player')} on the wheel`;
  });

  protected readonly player = computed(() => this.l().players.find((p) => p.id === this.l().picked) ?? null);
  protected readonly playerNo = computed(() => this.numberOf(this.l().picked));
  protected readonly specs = computed(() => {
    const p = this.player()!;
    return [['Batting', p.batting], ['Bowling', p.bowling], ['Age', p.age], ['Base price', money(p.basePrice)]];
  });

  protected readonly bid = computed(() => {
    const p = this.player()!, entered = this.store.bid();
    return entered?.player === p.id ? entered : { player: p.id, price: p.basePrice, team: null };
  });
  protected readonly bidders = computed(() => this.l().teams.map((team) => {
    const { count, left } = tally(this.l(), team.id);
    const full = count >= this.l().squadSize, poor = left < this.player()!.basePrice;
    return { team, off: full || poor, note: full ? 'Team is full' : poor ? 'Not enough purse' : `${money(left)} left` };
  }));
  protected readonly problem = computed(() => bidProblem(this.l(), this.player()!, this.bid().team, this.bid().price));
  protected readonly winner = computed(() => this.bidders().find((b) => b.team.id === this.bid().team && !b.off)?.team ?? null);

  protected readonly last = computed(() => this.l().results.at(-1) ?? null);
  protected readonly buyer = computed(() => this.l().teams.find((t) => t.id === this.last()?.team) ?? null);
  protected readonly tallyText = computed(() => {
    const l = this.l(), sold = sales(l).length, unsold = l.results.length - sold;
    return `${sold} sold, ${this.waiting().length} to go${unsold ? `, ${unsold} unsold` : ''}`;
  });

  constructor() {
    effect(() => {
      const l = this.l();
      if (this.spinning() || isBusy(l)) return;
      if (!isStarted(l) && !isReady(l)) this.store.go('setup', true);
      else if (!this.waiting().length && this.view() === 'WHEEL') this.store.go('squads', true);
    });
    if (untracked(this.store.autoSpin)) this.startSoon();
  }

  protected numberOf(id: string | null): number {
    return this.l().players.findIndex((p) => p.id === id) + 1;
  }

  private async startSoon(): Promise<void> {
    this.store.autoSpin.set(false);
    if (isBusy(this.l())) return;
    this.dismissed.set(this.l().picked);
    await wait(600);
    if (!this.gone && this.view() === 'WHEEL') await this.spin();
  }

  protected async spin(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.store.paused = true;
    const numbers = this.numbers();
    const next = await this.store.send('POST', '/auction/spin', undefined, false); // the server has chosen; show it only when the wheel stops
    const no = next ? next.players.findIndex((p) => p.id === next.picked) + 1 : 0;
    const i = numbers.indexOf(no);
    if (next && i >= 0 && !this.gone) {
      this.held = next;
      const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
      const slice = 360 / numbers.length;
      const target = -((i + 0.5) * slice) + (Math.random() - 0.5) * slice * 0.6;
      this.spinning.set({ numbers, no, landed: calm });
      this.turn.update((from) => from + (calm ? 0 : 1800) + ((((target - from) % 360) + 360) % 360));
      if (!calm) {
        await wait(4300);
        this.spinning.update((s) => s && { ...s, landed: true });
      }
      await wait(2400);
    }
    this.held = null;
    this.store.accept(next);
    this.spinning.set(null);
    this.store.paused = false;
    this.busy.set(false);
  }

  protected setPhoto(file: File): Promise<void> {
    return this.store.setPhoto(this.player()!.id, file);
  }

  protected openBidding(): Promise<void> {
    return this.act('/auction/open', { player: this.l().picked });
  }

  protected setBid(patch: { price?: number; team?: string | null }): void {
    this.store.bid.set({ ...this.bid(), ...patch });
  }

  protected async finish(sold: boolean): Promise<void> {
    const { player, price, team } = this.bid();
    this.dismissed.set(null);
    await this.act('/auction/result', sold ? { player, team, price } : { player, team: null, price: 0 });
  }

  protected next(): void {
    if (this.waiting().length) this.startSoon();
    else this.store.go('squads');
  }

  protected async undo(): Promise<void> {
    this.busy.set(true);
    await this.store.undo();
    this.busy.set(false);
  }

  private async act(path: string, body: unknown): Promise<void> {
    this.busy.set(true);
    await this.store.send('POST', path, body);
    this.busy.set(false);
  }

  ngOnDestroy(): void {
    this.gone = true;
    this.store.paused = false;
    this.store.accept(this.held); // left while the wheel was turning
  }
}
