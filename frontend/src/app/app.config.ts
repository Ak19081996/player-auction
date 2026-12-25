import { HttpErrorResponse, HttpInterceptorFn, provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, inject, provideBrowserGlobalErrorListeners } from '@angular/core';
import { Router, provideRouter, withComponentInputBinding, withInMemoryScrolling } from '@angular/router';
import { tap } from 'rxjs';
import { routes } from './app.routes';
import { SessionStore } from './core/session';

/** When the sign-in has run out, go to the sign-in page and come back afterwards. */
const signedOut: HttpInterceptorFn = (req, next) => {
  const session = inject(SessionStore), router = inject(Router);
  return next(req).pipe(
    tap({
      error: (e: unknown) => {
        if (e instanceof HttpErrorResponse && e.status === 401 && !req.url.endsWith('/login')) session.ended(router.url);
      },
    }),
  );
};

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(withInterceptors([signedOut])), // also sends the CSRF token by itself
    provideRouter(routes, withComponentInputBinding(), withInMemoryScrolling({ scrollPositionRestoration: 'top' })),
  ],
};
