import { describe, expect, it } from 'vitest';
import german from './de-CH.json';
import english from './en.json';

describe('Staff console translations', () => {
  it('offers the same messages in Swiss Standard German and English', () => {
    expect(Object.keys(german).sort()).toEqual(Object.keys(english).sort());
    for (const dictionary of [german, english]) {
      for (const [key, message] of Object.entries(dictionary)) {
        expect(message.trim(), key).not.toBe('');
      }
    }
  });

  it('uses Swiss spelling in the German interface', () => {
    expect(Object.values(german).join(' ')).not.toMatch(/[ßẞ]/);
  });
});
