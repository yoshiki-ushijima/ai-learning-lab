import type { SearchCriteria } from './types';

const SEARCH_KEY = 'daily-report-search-state';

export interface SearchState {
  criteria: SearchCriteria;
  scrollY: number;
  view: 'calendar' | 'list';
}

export function loadSearchState(): SearchState | null {
  const value = sessionStorage.getItem(SEARCH_KEY);
  if (!value) return null;
  try { return JSON.parse(value) as SearchState; } catch { return null; }
}

export function saveSearchState(state: SearchState): void {
  sessionStorage.setItem(SEARCH_KEY, JSON.stringify(state));
}

export function clearProtectedState(): void {
  sessionStorage.removeItem(SEARCH_KEY);
}

export function reportIsEditable(role: string, own: boolean, status: string): boolean {
  return role === 'EMPLOYEE' && own && (status === 'DRAFT' || status === 'REJECTED');
}
