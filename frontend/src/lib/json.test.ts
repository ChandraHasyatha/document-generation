import { describe, expect, it } from 'vitest';
import { parseJsonObject } from './json';

describe('parseJsonObject', () => {
  it('parses nested document data', () => {
    expect(parseJsonObject('{"customer":{"name":"Ada"}}')).toEqual({ customer: { name: 'Ada' } });
  });

  it('rejects malformed JSON and non-object JSON', () => {
    expect(() => parseJsonObject('{broken')).toThrow('valid JSON');
    expect(() => parseJsonObject('[1, 2]')).toThrow('JSON object');
    expect(() => parseJsonObject('null')).toThrow('JSON object');
  });

  it('can require at least one property for a generation request', () => {
    expect(() => parseJsonObject('{}', true)).toThrow('must not be empty');
    expect(parseJsonObject('{"number":"INV-1"}', true)).toEqual({ number: 'INV-1' });
  });
});
