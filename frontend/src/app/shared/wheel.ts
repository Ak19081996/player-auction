import { Component, computed, input } from '@angular/core';

const TONES = ['#4cc0f5', '#f2fbff', '#9becb4'];

/** The wheel. It only draws: the page decides which number wins and how far to turn. */
@Component({
  selector: 'app-wheel',
  template: `
    <div class="rim metal"></div>
    <div class="ring"></div>
    @for (deg of pegs; track deg) {
      <div class="peg" [style.transform]="'rotate(' + deg + 'deg)'"><span></span></div>
    }
    <div class="face" [style.background]="colours()" [style.transform]="'rotate(' + turn() + 'deg)'" [class.turning]="turning()">
      @for (s of slices(); track s.no) {
        <div class="slice" [style.transform]="'rotate(' + s.deg + 'deg)'"><span [style.font-size.px]="size()" [class.underlined]="s.underlined">{{ s.no }}</span></div>
      }
    </div>
    <div class="shine"></div>
    @if (selected(); as no) {
      <div class="plate metal"></div>
      <div class="result" role="status"><span>Selected number</span><strong [class.long]="no > 99">{{ no }}</strong></div>
    } @else {
      <div class="hub metal"></div>
      <div class="cap"></div>
    }
    <svg class="pointer" aria-hidden="true" viewBox="0 -3 40 63"><path d="M20 58L4 16a17 17 0 1 1 32 0z" fill="#dfe4e7" /><path d="M20 58L4 16A17 17 0 0 1 20 1z" fill="#ffffff" /><circle cx="20" cy="17" r="6" fill="#0a74c4" /></svg>
  `,
  styleUrl: './wheel.css',
})
export class Wheel {
  readonly numbers = input.required<number[]>();
  readonly turn = input(0);
  readonly turning = input(false);
  readonly selected = input<number | null>(null);
  protected readonly pegs = Array.from({ length: 24 }, (_, i) => i * 15 + 7.5);

  protected readonly size = computed(() => {
    const n = this.numbers().length;
    return n > 100 ? 8 : n > 60 ? 12 : n > 36 ? 16 : n > 20 ? 22 : n > 12 ? 30 : 40;
  });
  protected readonly slices = computed(() => {
    const step = 360 / this.numbers().length;
    // 6, 9, 66 and so on look alike upside down, so they are underlined.
    return this.numbers().map((no, i) => ({ no, deg: (i + 0.5) * step, underlined: /^[0689]*[69][0689]*$/.test(String(no)) }));
  });
  protected readonly colours = computed(() => {
    const n = this.numbers().length, step = 360 / n, gap = Math.min(0.35, step / 12);
    if (n < 2) return TONES[0];
    const tone = (i: number) => (i === n - 1 && n % 3 === 1 ? TONES[1] : TONES[i % 3]); // the last slice must differ from the first
    return `conic-gradient(${this.numbers().map((_, i) => {
      const a = i * step, z = a + step;
      return `#ffffff ${a}deg ${a + gap}deg, ${tone(i)} ${a + gap}deg ${z - gap}deg, #ffffff ${z - gap}deg ${z}deg`;
    }).join(', ')})`;
  });
}
