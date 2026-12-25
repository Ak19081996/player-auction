import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Api, messageOf } from '../core/api';
import { crestUrl, plural } from '../core/format';
import { LeagueStore } from '../core/league-store';
import { FORMATS, League, LeagueDetails } from '../core/models';
import { FileButton, TopBar } from '../shared/ui';

/** Registers a league, or edits the one that is open. */
@Component({
  selector: 'app-league-form',
  imports: [FormsModule, FileButton, TopBar],
  template: `
    @if (!editing) {
      <app-top-bar />
    }
    <main><div class="wrap narrow">
      <h1>{{ editing ? 'Edit league' : 'Register a league' }}</h1>
      <form class="card panel" (ngSubmit)="save()">
        <div class="row">
          <img class="logo" [src]="crest()" alt="" />
          <div class="stack tight">
            <app-file-button [disabled]="busy()" (picked)="setLogo($event)">{{ form().logo ? 'Change logo' : 'Upload logo' }}</app-file-button>
            <span class="hint">Without a logo, the league’s initials are used.</span>
          </div>
        </div>
        <div class="fields">
          <label class="field">League name<input name="name" maxlength="80" autocomplete="off" [ngModel]="form().name" (ngModelChange)="set({ name: $event })" /></label>
          <label class="field">Season<input name="season" maxlength="20" autocomplete="off" [ngModel]="form().season" (ngModelChange)="set({ season: $event })" /></label>
          <label class="field">Format
            <select name="format" [ngModel]="form().format" (ngModelChange)="set({ format: $event })">@for (f of formats; track f) {<option [value]="f">{{ f }}</option>}</select>
          </label>
          <label class="field">Ground<input name="venue" maxlength="80" autocomplete="off" [ngModel]="form().venue" (ngModelChange)="set({ venue: $event })" /></label>
          <label class="field">Auction date<input name="auctionDate" type="date" [ngModel]="form().auctionDate" (ngModelChange)="set({ auctionDate: $event || null })" /></label>
          <label class="field">First match<input name="startDate" type="date" [ngModel]="form().startDate" (ngModelChange)="set({ startDate: $event || null })" /></label>
          <label class="field">Organiser<input name="organiser" maxlength="80" autocomplete="off" [ngModel]="form().organiser" (ngModelChange)="set({ organiser: $event })" /></label>
          <label class="field">Organiser’s phone<input name="phone" maxlength="30" inputmode="tel" autocomplete="off" [ngModel]="form().phone" (ngModelChange)="set({ phone: $event })" /></label>
        </div>
        @if (error()) {
          <p role="alert" class="alert">{{ error() }}</p>
        }
        <div class="row">
          <button class="btn go" [disabled]="busy()">{{ editing ? 'Save changes' : 'Register league' }}</button>
          <button type="button" class="btn" (click)="leave()">Cancel</button>
        </div>
      </form>
      @if (editing) {
        <section class="card panel">
          <h2>Delete this league</h2>
          @if (confirming()) {
            <p>This removes {{ editing.name }} with its {{ plural(editing.players.length, 'player') }}, {{ plural(editing.teams.length, 'team') }} and auction results. It cannot be undone.</p>
            <div class="row">
              <button type="button" class="btn danger" [disabled]="busy()" (click)="remove(editing.id)">Delete for good</button>
              <button type="button" class="btn" (click)="confirming.set(false)">Keep it</button>
            </div>
          } @else {
            <div><button type="button" class="btn" (click)="confirming.set(true)">Delete league…</button></div>
          }
        </section>
      }
    </div></main>
  `,
})
export class LeagueForm {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly store = inject(LeagueStore, { optional: true });
  protected readonly editing = this.store?.league() ?? null;
  protected readonly formats = FORMATS;
  protected readonly plural = plural;
  protected readonly form = signal(this.details(this.editing));
  protected readonly crest = computed(() => crestUrl(this.form()));
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly confirming = signal(false);

  private details(l: League | null): LeagueDetails {
    return {
      name: l?.name ?? '', season: l?.season ?? '', format: l?.format ?? 'T20', venue: l?.venue ?? '', auctionDate: l?.auctionDate ?? null,
      startDate: l?.startDate ?? null, organiser: l?.organiser ?? '', phone: l?.phone ?? '', logo: l?.logo ?? null,
    };
  }

  protected set(patch: Partial<LeagueDetails>): void {
    this.form.update((f) => ({ ...f, ...patch }));
    this.error.set('');
  }

  protected setLogo(file: File): Promise<void> {
    return this.attempt(async () => this.set({ logo: await this.api.uploadImage(file, 'logo') }));
  }

  protected save(): Promise<void> {
    return this.attempt(async () => {
      const path = this.editing ? `/leagues/${this.editing.id}` : '/leagues';
      const l = await this.api.send<League>(this.editing ? 'PUT' : 'POST', path, this.form());
      this.store?.accept(l);
      this.router.navigate(['/leagues', l.id, 'overview']);
    });
  }

  protected remove(id: string): Promise<void> {
    return this.attempt(async () => {
      await this.api.send('DELETE', `/leagues/${id}`);
      this.router.navigate(['/']);
    });
  }

  protected leave(): void {
    this.router.navigate(this.editing ? ['/leagues', this.editing.id, 'overview'] : ['/']);
  }

  private async attempt(work: () => Promise<void>): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    try {
      await work();
    } catch (e) {
      this.error.set(messageOf(e));
    } finally {
      this.busy.set(false);
    }
  }
}
