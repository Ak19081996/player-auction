export const money = (n: number) => `₹${n.toLocaleString('en-IN')}`;
export const digits = (s: string) => Number(s.replace(/\D/g, '').slice(0, 10)) || 0;
export const plural = (n: number, word: string) => `${n} ${word}${n === 1 ? '' : 's'}`;

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
export function day(iso: string | null, missing = 'Not set'): string {
  if (!iso) return missing;
  const [y, m, d] = iso.split('-').map(Number);
  return `${d} ${MONTHS[m - 1]} ${y}`;
}

/** Short letters for a team or league: "Harbour Hawks" is HH. */
export function initials(name: string): string {
  const words = name.trim().split(/\s+/).filter(Boolean);
  const first = (word: string, n: number) => Array.from(word).slice(0, n).join('');
  return (words.length > 1 ? words.slice(0, 3).map((w) => first(w, 1)).join('') : first(words[0] ?? '?', 2)).toUpperCase();
}

const svg = (s: string) => `data:image/svg+xml,${encodeURIComponent(s)}`;
const imageUrl = (id: string) => `/api/images/${id}`;

const HEADSHOT = svg(
  '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 300 360" width="600" height="720"><defs><linearGradient id="b" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#e8f8ff"/><stop offset="1" stop-color="#a8dcf8"/></linearGradient><linearGradient id="f" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#62bcea"/><stop offset="1" stop-color="#2b87c4"/></linearGradient></defs><rect width="300" height="360" fill="url(#b)"/><path d="M150 62c36 0 58 26 58 66 0 28-10 52-26 66v22c0 10 8 16 22 21 42 14 70 30 76 72 2 16 3 34 3 51H17c0-17 1-35 3-51 6-42 34-58 76-72 14-5 22-11 22-21v-22c-16-14-26-38-26-66 0-40 22-66 58-66z" fill="url(#f)"/></svg>',
);

/** The player's photo, or a plain silhouette. */
export const photoUrl = (photo: string | null | undefined) => (photo ? imageUrl(photo) : HEADSHOT);

/** The league's logo, or a shield with its initials. */
export function crestUrl(l: { name: string; logo: string | null }): string {
  if (l.logo) return imageUrl(l.logo);
  const letters = initials(l.name).replace(/[&<>"']/g, '');
  return svg(
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 112" width="400" height="448"><path d="M50 2l44 13v43c0 26-18 42-44 52C24 100 6 84 6 58V15z" fill="#ffffff"/><path d="M50 8l38 11v39c0 22-15 36-38 45C27 94 12 80 12 58V19z" fill="#0a74c4"/><path d="M50 8l38 11v39c0 22-15 36-38 45z" fill="#2a93dc"/><text x="50" y="64" text-anchor="middle" font-family="Arial,Helvetica,sans-serif" font-weight="700" font-size="${letters.length > 2 ? 27 : 34}" fill="#ffffff">${letters}</text></svg>`,
  );
}
