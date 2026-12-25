// The same auction rules the server enforces (AuctionRules.java), used here to explain things before they are sent.
import { money } from './format';
import { League, Player } from './models';

export const wheelSize = (l: League) => l.totalPlayers ?? l.players.length;

/** Players still to be picked, in registration order. */
export function pool(l: League): Player[] {
  const done = new Set(l.results.map((r) => r.player));
  return l.players.slice(0, wheelSize(l)).filter((p) => !done.has(p.id));
}

export function setupProblem(l: League): string {
  if (l.teams.length < 2) return 'Add at least two teams.';
  if (wheelSize(l) < 1) return 'Register at least one player.';
  if (l.purse < 1) return 'Enter a purse for each team.';
  if (l.squadSize < 1) return 'Enter how many players a team can have.';
  return '';
}

export const isReady = (l: League) => !setupProblem(l) && wheelSize(l) <= l.players.length;
export const isStarted = (l: League) => l.results.length > 0;
export const isComplete = (l: League) => isStarted(l) && !pool(l).length;
export const isBusy = (l: League) => l.stage === 'PHOTO' || l.stage === 'CARD';
export const sales = (l: League) => l.results.filter((r) => r.team);

export function tally(l: League, team: string) {
  const bought = l.results.filter((r) => r.team === team);
  return { bought, count: bought.length, left: l.purse - bought.reduce((sum, r) => sum + r.price, 0) };
}

/** Why this bid cannot be accepted, or '' when it can. */
export function bidProblem(l: League, player: Player, teamId: string | null, price: number): string {
  if (price < player.basePrice) return `The bid must be at least ${money(player.basePrice)}.`;
  const team = l.teams.find((t) => t.id === teamId);
  if (!team) return '';
  const { left } = tally(l, team.id);
  return price > left ? `${team.name} has only ${money(left)} left.` : '';
}
