import { Injectable, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api, ApiError, messageOf } from './api';
import { League, PlayerDetails } from './models';

/** Holds the open league, sends its changes, and keeps it in step with other devices. Provided once per open league. */
@Injectable()
export class LeagueStore {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly state = signal<League | null>(null);
  private queue: Promise<unknown> = Promise.resolve();
  private id = '';

  readonly current = this.state.asReadonly();
  readonly error = signal('');
  /** Set by "Start auction" and "Next player", so the wheel turns without another click. */
  readonly autoSpin = signal(false);
  /** The bid being entered. Kept here so that looking at another tab does not lose it. */
  readonly bid = signal<{ player: string; price: number; team: string | null } | null>(null);
  /** True while the wheel turns, so that an update does not give the result away. */
  paused = false;

  open(id: string): Promise<void> {
    this.id = id;
    return this.refresh();
  }

  league(): League {
    const l = this.state();
    if (!l) throw new Error('No league is open.');
    return l;
  }

  /** Takes a newer copy. Answers can arrive out of order, so older ones are ignored. */
  accept(l: League | null): void {
    if (l && l.version >= (this.state()?.version ?? 0)) this.state.set(l);
  }

  async refresh(): Promise<void> {
    const v = this.state()?.version;
    this.accept(await this.api.send<League | null>('GET', `/leagues/${this.id}${v ? `?version=${v}` : ''}`));
  }

  /** Sends one change at a time, in order. Gives back the league, or null after showing what went wrong. */
  send(method: string, path: string, body?: unknown, keep = true): Promise<League | null> {
    const job = this.queue.then(async () => {
      this.error.set('');
      try {
        const l = await this.api.send<League>(method, `/leagues/${this.id}${path}`, body);
        if (keep) this.accept(l);
        return l;
      } catch (e) {
        if (e instanceof ApiError && e.status === 409) await this.refresh().catch(() => undefined);
        this.error.set(messageOf(e));
        return null;
      }
    });
    this.queue = job;
    return job;
  }

  /** Resolves once every change made so far has been saved or refused. */
  settled(): Promise<unknown> {
    return this.queue;
  }

  go(tab: string, replaceUrl = false): void {
    this.router.navigate(['/leagues', this.id, tab], { replaceUrl });
  }

  startWheel(): void {
    this.autoSpin.set(true);
    this.go('auction');
  }

  async setPhoto(playerId: string, file: File): Promise<void> {
    try {
      const photo = await this.api.uploadImage(file, 'photo');
      const { id, ...details } = this.league().players.find((p) => p.id === playerId)!;
      await this.send('PUT', `/players/${id}`, { ...details, photo } satisfies PlayerDetails);
    } catch (e) {
      this.error.set(messageOf(e));
    }
  }

  async undo(): Promise<void> {
    const l = this.league(), last = l.results.at(-1);
    if (!last || !(await this.send('POST', '/auction/undo', { player: last.player }))) return;
    const base = l.players.find((p) => p.id === last.player)!.basePrice;
    this.bid.set({ player: last.player, price: last.price || base, team: last.team });
    this.go('auction');
  }
}
