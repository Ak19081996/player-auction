import { Component, OnDestroy, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { plural } from '../core/format';
import { LeagueStore } from '../core/league-store';
import { AuctionSetup, League, TEAM_COLORS, Team } from '../core/models';
import { isBusy, isComplete, isReady, isStarted, setupProblem, wheelSize } from '../core/rules';
import { NumberInput } from '../shared/number-input';
import { Badge, Icon } from '../shared/ui';

@Component({
  selector: 'app-setup',
  imports: [Badge, Icon, NumberInput, RouterLink],
  templateUrl: './setup.html',
})
export class Setup implements OnDestroy {
  private readonly store = inject(LeagueStore);
  /** Numbers changed here but not yet saved. */
  private readonly draft = signal<Partial<AuctionSetup>>({});
  private unsaved = false;
  private timer = 0;

  protected readonly l = computed<League>(() => ({ ...this.store.league(), ...this.draft() }));
  protected readonly total = computed(() => wheelSize(this.l()));
  protected readonly started = computed(() => isStarted(this.l()));
  protected readonly ready = computed(() => isReady(this.l()));
  protected readonly short = computed(() => this.total() - this.l().players.length);
  protected readonly plural = plural;

  protected readonly note = computed(() => {
    const total = this.total(), have = this.l().players.length, short = this.short();
    if (short > 0) return `${have} registered so far, ${short} still to add.`;
    if (short < 0) return `Only numbers 1 to ${total} go on the wheel. ${have} are registered.`;
    return `Matches the ${plural(have, 'player')} registered.`;
  });
  protected readonly problem = computed(() => {
    const l = this.l(), places = l.teams.length * l.squadSize;
    return setupProblem(l) || (places < this.total() ? `The teams have room for ${places} of ${this.total()} players.` : '');
  });
  protected readonly startLabel = computed(() => {
    if (isComplete(this.l())) return 'View squads';
    return this.started() || isBusy(this.l()) ? 'Continue auction' : 'Start auction';
  });

  protected set(patch: Partial<AuctionSetup>): void {
    this.draft.update((d) => ({ ...d, ...patch }));
    this.unsaved = true;
    clearTimeout(this.timer);
  }

  protected step(by: number): void {
    this.set({ totalPlayers: Math.min(500, Math.max(1, this.total() + by)) });
    this.timer = window.setTimeout(() => this.save(), 500); // so that quick clicks are saved once
  }

  protected async save(): Promise<void> {
    clearTimeout(this.timer);
    if (!this.unsaved) return;
    this.unsaved = false;
    const { totalPlayers, purse, squadSize } = this.l();
    await this.store.send('PUT', '/setup', { totalPlayers, purse, squadSize } satisfies AuctionSetup);
    if (!this.unsaved) this.draft.set({});
  }

  protected async start(): Promise<void> {
    await this.save();
    await this.store.settled();
    const l = this.store.league();
    if (!isReady(l)) return;
    if (isStarted(l) || isBusy(l)) this.store.go(isComplete(l) ? 'squads' : 'auction');
    else this.store.startWheel();
  }

  protected addTeam(): void {
    const n = this.l().teams.length;
    this.store.send('POST', '/teams', { name: `Team ${n + 1}`, color: TEAM_COLORS[n % TEAM_COLORS.length] });
  }

  protected async change(t: Team, patch: Partial<Team>, box: HTMLInputElement): Promise<void> {
    const { id, name, color } = t;
    if (!(await this.store.send('PUT', `/teams/${id}`, { name, color, ...patch }))) box.value = box.type === 'color' ? color : name;
  }

  protected removeTeam(t: Team): void {
    this.store.send('DELETE', `/teams/${t.id}`);
  }

  ngOnDestroy(): void {
    this.save();
  }
}
