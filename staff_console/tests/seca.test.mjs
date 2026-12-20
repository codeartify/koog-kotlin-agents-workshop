import { test } from 'node:test';
import assert from 'node:assert/strict';
import { seca } from '../src/app/seca.ts';

const csv = '\ufeff"Wert","Einheit","9 May 2026 at 09:00","1 Mar 2026 at 10:00"\r\n' +
  '"Skelettmuskelmasse","kg","","31.3"\r\n"Gewicht","kg","78,5","80"';

test('missing muscle stays missing instead of taking an older value', () => {
  const [current, earlier] = seca(csv);
  assert.equal(current.date, '2026-05-09');
  assert.equal(current.weight, 78.5);
  assert.equal(current.muscle, null);
  assert.equal(earlier.muscle, 31.3);
});

test('rejects shifted columns, invalid dates and unexpected units', () => {
  assert.throws(() => seca(csv.replace(',"80"', '')));
  assert.throws(() => seca(csv.replace('9 May', '31 Feb')));
  assert.throws(() => seca(csv.replace('kg', 'lb')));
});
