import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { clearProtectedState, loadSearchState, reportIsEditable, saveSearchState } from '../src/state';
import type { SearchState } from '../src/state';

const storage = (() => {
  const values = new Map<string, string>();
  return {
    getItem: vi.fn((key: string) => values.get(key) ?? null),
    setItem: vi.fn((key: string, value: string) => { values.set(key, value); }),
    removeItem: vi.fn((key: string) => { values.delete(key); }),
    clear: () => { values.clear(); },
  };
})();

beforeEach(() => {
  // セッションストレージを毎回初期化する。
  storage.clear();
  storage.getItem.mockClear();
  storage.setItem.mockClear();
  storage.removeItem.mockClear();
  vi.stubGlobal('sessionStorage', storage);
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('report edit permission hint', () => {
  // 編集可否ルールの組み合わせを確認する。
  it('allows only an employee to edit their draft or rejected report', () => {
    expect(reportIsEditable('EMPLOYEE', true, 'DRAFT')).toBe(true);
    expect(reportIsEditable('EMPLOYEE', true, 'REJECTED')).toBe(true);
    expect(reportIsEditable('EMPLOYEE', true, 'PENDING')).toBe(false);
    expect(reportIsEditable('EMPLOYEE', false, 'DRAFT')).toBe(false);
    expect(reportIsEditable('ADMIN', true, 'DRAFT')).toBe(false);
  });

  // 正常な検索状態は保存・復元できる。
  it('saves and restores search state', () => {
    const state: SearchState = {
      criteria: {
        month: '2026-12',
        from: '2026-12-01',
        to: '2026-12-31',
        employeeId: 'E001',
        groupId: 'G001',
        status: 'DRAFT',
        holidayType: 'WORKDAY',
      },
      scrollY: 240,
      view: 'calendar',
    };
    saveSearchState(state);
    expect(storage.setItem).toHaveBeenCalledTimes(1);
    expect(loadSearchState()).toEqual(state);
  });

  // 破損JSONは安全に破棄する。
  it('returns null when persisted json is corrupted', () => {
    storage.setItem('daily-report-search-state', '{broken-json');
    expect(loadSearchState()).toBeNull();
  });

  // 保存値が無い場合はnullを返す。
  it('returns null when persisted state is absent', () => {
    expect(loadSearchState()).toBeNull();
  });

  // 保護状態削除時にキーが消える。
  it('clears protected state from storage', () => {
    storage.setItem('daily-report-search-state', '{"dummy":true}');
    clearProtectedState();
    expect(storage.removeItem).toHaveBeenCalledWith('daily-report-search-state');
    expect(loadSearchState()).toBeNull();
  });
});
