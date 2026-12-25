import { Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { messageOf } from '../core/api';
import { SessionStore } from '../core/session';
import { TopBar } from '../shared/ui';

@Component({
  selector: 'app-sign-in',
  imports: [FormsModule, TopBar],
  template: `
    <app-top-bar />
    <main class="hero sign-in">
      <form class="card panel" (ngSubmit)="submit()">
        <h1>{{ creating() ? 'Create your account' : 'Sign in' }}</h1>
        <p class="muted">Your leagues, players and auctions are saved to your account, so you can open them from any device.</p>
        <label class="field">Email<input name="email" type="email" autocomplete="email" required [(ngModel)]="email" /></label>
        <label class="field">
          Password<input name="password" type="password" required [autocomplete]="creating() ? 'new-password' : 'current-password'" [(ngModel)]="password" />
          @if (creating()) {
            <span class="hint">At least 8 characters.</span>
          }
        </label>
        @if (error()) {
          <p role="alert" class="alert">{{ error() }}</p>
        }
        <button class="btn go big" [disabled]="busy()">{{ busy() ? 'One moment…' : creating() ? 'Create account' : 'Sign in' }}</button>
        @if (session.current()?.allowSignup) {
          <button type="button" class="link" (click)="creating.set(!creating()); error.set('')">
            {{ creating() ? 'I already have an account' : 'Create a new account' }}
          </button>
        }
      </form>
    </main>
  `,
})
export class SignIn {
  protected readonly session = inject(SessionStore);
  private readonly router = inject(Router);
  /** The page to go back to, from the address bar. */
  readonly to = input<string>();
  protected readonly creating = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected email = '';
  protected password = '';

  constructor() {
    this.session.load().then(
      (s) => { if (s.email) this.leave(); },
      (e) => this.error.set(messageOf(e)),
    );
  }

  protected async submit(): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    try {
      await this.session.load(); // also fetches the CSRF token, should the first try have failed
      await this.session.enter(this.creating() ? 'signup' : 'login', this.email, this.password);
      this.leave();
    } catch (e) {
      this.error.set(messageOf(e));
    } finally {
      this.busy.set(false);
    }
  }

  private leave(): void {
    const to = this.to();
    this.router.navigateByUrl(to?.startsWith('/leagues/') ? to : '/', { replaceUrl: true });
  }
}
