import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A failed request, with a sentence that can be shown as it is. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
  }
}

export const messageOf = (e: unknown) => (e instanceof ApiError ? e.message : 'Something went wrong. Try again in a moment.');

@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);

  async send<T>(method: string, path: string, body?: unknown): Promise<T> {
    try {
      const headers: Record<string, string> = body instanceof Blob ? { 'Content-Type': body.type } : {};
      return await firstValueFrom(this.http.request<T>(method, `/api${path}`, { body, headers }));
    } catch (e) {
      const status = e instanceof HttpErrorResponse ? e.status : -1;
      const said = e instanceof HttpErrorResponse ? e.error?.error : null;
      throw new ApiError(status, said ?? (status === 0 ? 'No connection. Check the internet, then try again.' : messageOf(null)));
    }
  }

  /** Shrinks a picture in the browser, uploads it, and gives back its id. */
  async uploadImage(file: File, kind: 'photo' | 'logo'): Promise<string> {
    let bitmap: ImageBitmap;
    try {
      bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' });
    } catch {
      throw new ApiError(400, 'This picture cannot be opened. Try a JPG or PNG.');
    }
    const longest = kind === 'photo' ? 1000 : 400;
    const scale = Math.min(1, longest / Math.max(bitmap.width, bitmap.height));
    const canvas = document.createElement('canvas');
    canvas.width = Math.max(1, Math.round(bitmap.width * scale));
    canvas.height = Math.max(1, Math.round(bitmap.height * scale));
    canvas.getContext('2d')!.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
    bitmap.close();
    // Logos are often see-through, which JPG cannot keep.
    const blob = await new Promise<Blob | null>((done) => canvas.toBlob(done, kind === 'photo' ? 'image/jpeg' : 'image/png', 0.85));
    return (await this.send<{ id: string }>('POST', '/images', blob)).id;
  }
}
