import { Component, booleanAttribute, computed, input, output } from '@angular/core';
import { initials, money, photoUrl } from '../core/format';
import { League, Player, Team } from '../core/models';
import { tally } from '../core/rules';

/** A button that opens the picture chooser. */
@Component({
  selector: 'app-file-button',
  template: `<label class="btn file"><ng-content /><input type="file" accept="image/*" [disabled]="disabled()" (change)="chosen($event)" /></label>`,
})
export class FileButton {
  readonly disabled = input(false);
  readonly picked = output<File>();

  protected chosen(e: Event): void {
    const box = e.target as HTMLInputElement;
    const file = box.files?.[0];
    box.value = ''; // so that choosing the same file again still counts
    if (file) this.picked.emit(file);
  }
}

@Component({
  selector: 'app-icon',
  template: `<svg aria-hidden="true" width="19" height="19" viewBox="0 0 24 24"><path [attr.d]="path()" /></svg>`,
})
export class Icon {
  readonly name = input.required<'edit' | 'remove'>();
  protected readonly path = computed(() => (this.name() === 'edit' ? 'M4 20l1-5L16 4l4 4L9 19z' : 'M6 6l12 12M18 6L6 18'));
}

/** A team's colour and initials. */
@Component({
  selector: 'app-badge',
  template: `{{ letters() }}`,
  host: { 'aria-hidden': 'true', '[style.background]': 'team()?.color' },
})
export class Badge {
  readonly team = input<Team | null>(null);
  protected readonly letters = computed(() => (this.team() ? initials(this.team()!.name) : '–'));
}

@Component({
  selector: 'app-player-line',
  template: `
    @if (photo()) {
      <img class="thumb" [src]="url(player().photo)" alt="" loading="lazy" />
    }
    <span class="grow"><b>{{ player().name }}</b><span class="muted">, {{ player().role }}</span></span>
    <b class="nowrap"><ng-content /></b>
  `,
  host: { class: 'line' },
})
export class PlayerLine {
  readonly player = input.required<Player>();
  readonly photo = input(false, { transform: booleanAttribute });
  protected readonly url = photoUrl;
}

/** A team with its purse, its count and the players it has bought. */
@Component({
  selector: 'app-team-card',
  imports: [Badge, PlayerLine],
  template: `
    <div class="team-head" [style.background]="'color-mix(in srgb, ' + team().color + ' 13%, #ffffff)'">
      <app-badge [team]="team()" />
      <div class="grow">
        <h3>{{ team().name }}</h3>
        <div class="muted small">{{ money(sums().left) }} left</div>
      </div>
      <div class="count"><strong>{{ sums().count }}</strong><span class="muted small"> of {{ league().squadSize }} players</span></div>
    </div>
    @for (b of bought(); track b.player.id) {
      <app-player-line [player]="b.player" [photo]="photos()" [class.marked]="b.player.id === marked()">{{ money(b.price) }}</app-player-line>
    } @empty {
      <div class="line muted">No players yet</div>
    }
  `,
  host: { class: 'card team', role: 'group', '[attr.aria-label]': 'team().name' },
})
export class TeamCard {
  readonly league = input.required<League>();
  readonly team = input.required<Team>();
  readonly photos = input(false, { transform: booleanAttribute });
  readonly marked = input<string | null>(null);
  protected readonly money = money;
  protected readonly sums = computed(() => tally(this.league(), this.team().id));
  protected readonly bought = computed(() =>
    this.sums().bought.map((r) => ({ price: r.price, player: this.league().players.find((p) => p.id === r.player)! })),
  );
}

/** The bar at the top of the pages outside a league. */
@Component({
  selector: 'app-top-bar',
  template: `<div><span class="brand">Player auction</span><ng-content /></div>`,
  host: { class: 'top', role: 'banner' },
})
export class TopBar {}
