import { describe, expect, it } from 'vitest';
import { reportIsEditable } from '../src/state';

describe('report edit permission hint', () => {
  it('allows only an employee to edit their draft or rejected report', () => {
    expect(reportIsEditable('EMPLOYEE', true, 'DRAFT')).toBe(true);
    expect(reportIsEditable('EMPLOYEE', true, 'REJECTED')).toBe(true);
    expect(reportIsEditable('EMPLOYEE', true, 'PENDING')).toBe(false);
    expect(reportIsEditable('EMPLOYEE', false, 'DRAFT')).toBe(false);
    expect(reportIsEditable('ADMIN', true, 'DRAFT')).toBe(false);
  });
});
