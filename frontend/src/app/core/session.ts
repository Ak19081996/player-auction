import { Injectable, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from './api';
import { Session } from './models';

/** Who is signed in on this device. */
@Injectable({ providedIn: 'root' })
export class SessionStore {
  private readonly api = inject(Api);
  private readonly router = inject(Router);
  private readonly state = signal<Session | null>(null);
  readonly current = this.state.asReadonly();

  async load(): Promise<Session> {
    const known = this.state();
    if (known) return known;
    const s = await this.api.send<Session>('GET', '/me');
    this.state.set(s);
    return s;
  }

  async enter(how: 'login' | 'signup', email: string, password: string): Promise<void> {
    this.state.set(await this.api.send<Session>('POST', `/${how}`, { email, password }));
  }

  async signOut(): Promise<void> {
    await this.api.send('POST', '/logout').catch(() => undefined);
    this.ended();
  }

  /** The server no longer knows this session. Come back to the same page after signing in. */
  ended(returnTo?: string): void {
    this.state.update((s) => s && { ...s, email: null });
    this.router.navigate(['/sign-in'], { queryParams: { to: returnTo } });
  }
}
