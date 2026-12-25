import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Api, messageOf } from '../core/api';
import { money, photoUrl, plural } from '../core/format';
import { LeagueStore } from '../core/league-store';
import { BATTING, BOWLING, Player, PlayerDetails, ROLES } from '../core/models';
import { isStarted } from '../core/rules';
import { NumberInput } from '../shared/number-input';
import { FileButton, Icon } from '../shared/ui';

const BLANK: PlayerDetails = { name: '', role: 'Batter', age: null, batting: 'Right-hand', bowling: 'Right-arm pace', basePrice: 3000, photo: null };

@Component({
  selector: 'app-players',
  imports: [FormsModule, FileButton, Icon, NumberInput],
  templateUrl: './players.html',
})
export class Players {
  private readonly api = inject(Api);
  private readonly store = inject(LeagueStore);
  protected readonly l = () => this.store.league();
  protected readonly started = computed(() => isStarted(this.l()));
  protected readonly editing = signal<string | null>(null);
  protected readonly form = signal<PlayerDetails>(BLANK);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly roles = ROLES;
  protected readonly batting = BATTING;
  protected readonly bowling = BOWLING;
  protected readonly money = money;
  protected readonly plural = plural;
  protected readonly photo = photoUrl;

  protected set(patch: Partial<PlayerDetails>): void {
    this.form.update((f) => ({ ...f, ...patch }));
    this.error.set('');
  }

  protected edit({ id, ...details }: Player): void {
    this.editing.set(id);
    this.form.set(details);
    this.error.set('');
    document.getElementById('player-form')?.scrollIntoView({ block: 'nearest' });
  }

  protected clear(): void {
    this.editing.set(null);
    this.form.set(BLANK);
    this.error.set('');
  }

  protected async setPhoto(file: File): Promise<void> {
    this.busy.set(true);
    try {
      this.set({ photo: await this.api.uploadImage(file, 'photo') });
    } catch (e) {
      this.error.set(messageOf(e));
    }
    this.busy.set(false);
  }

  protected async save(): Promise<void> {
    const f = this.form(), id = this.editing();
    if (!f.name.trim()) return this.error.set('Enter the player’s name.');
    if (!f.age) return this.error.set('Enter the player’s age.');
    if (!f.basePrice) return this.error.set('Enter a base price.');
    this.busy.set(true);
    const saved = await this.store.send(id ? 'PUT' : 'POST', id ? `/players/${id}` : '/players', f);
    this.busy.set(false);
    if (saved) {
      this.clear();
      document.getElementById('player-name')?.focus();
    }
  }

  protected async remove(p: Player): Promise<void> {
    if (!confirm(`Remove ${p.name}?`)) return;
    if ((await this.store.send('DELETE', `/players/${p.id}`)) && this.editing() === p.id) this.clear();
  }

  protected finish(): void {
    if (this.l().players.length) this.store.go('setup');
    else this.error.set('Register at least one player first.');
  }
}
