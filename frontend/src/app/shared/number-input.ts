import { Directive, ElementRef, booleanAttribute, effect, inject, input, output } from '@angular/core';
import { digits, money } from '../core/format';

/** A text box for whole numbers. With `currency` it shows ₹1,00,000 while typing. */
@Directive({ selector: 'input[appNumber]', host: { inputmode: 'numeric', autocomplete: 'off', '(input)': 'typed()' } })
export class NumberInput {
  private readonly el = inject<ElementRef<HTMLInputElement>>(ElementRef).nativeElement;
  readonly appNumber = input.required<number | null>();
  readonly currency = input(false, { transform: booleanAttribute });
  readonly appNumberChange = output<number>();

  constructor() {
    effect(() => {
      const text = this.show(this.appNumber() ?? 0);
      if (this.el.value !== text) this.el.value = text;
    });
  }

  private show(n: number): string {
    return !n ? '' : this.currency() ? money(n) : String(n);
  }

  protected typed(): void {
    const { value, selectionStart } = this.el;
    const after = value.slice(selectionStart ?? value.length).replace(/\D/g, '').length; // digits right of the cursor
    const n = digits(value);
    const text = this.show(n);
    this.el.value = text;
    let at = text.length;
    for (let left = after; left > 0 && at > 0; at--) if (/\d/.test(text[at - 1])) left--;
    this.el.setSelectionRange(at, at);
    this.appNumberChange.emit(n);
  }
}
