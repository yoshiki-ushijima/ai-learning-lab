import type { SearchCriteria } from './types';

const SEARCH_KEY = 'daily-report-search-state';

export interface SearchState {
  criteria: SearchCriteria;
  scrollY: number;
  view: 'calendar' | 'list';
}

/** セッションに保存した検索状態を復元する。 */
export function loadSearchState(): SearchState | null {
  const value = sessionStorage.getItem(SEARCH_KEY);
  if (!value) return null;
  try { return JSON.parse(value) as SearchState; } catch { return null; }
}

/** 検索条件と表示位置をセッションに保存する。 */
export function saveSearchState(state: SearchState): void {
  sessionStorage.setItem(SEARCH_KEY, JSON.stringify(state));
}

/** セッションに保存した保護対象の状態を削除する。 */
export function clearProtectedState(): void {
  sessionStorage.removeItem(SEARCH_KEY);
}

/** 利用者と日報状態から編集可否を判定する。 */
export function reportIsEditable(role: string, own: boolean, status: string): boolean {
  return role === 'EMPLOYEE' && own && (status === 'DRAFT' || status === 'REJECTED');
}
