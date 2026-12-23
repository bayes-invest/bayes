import { describe, expect, it } from 'vitest';
import { dartUrl } from './dart-url';

describe('REQ-WEB-11 DART 원문 주소', () => {
  it('접수번호를 그대로 붙인다', () => {
    expect(dartUrl('20261223000001')).toBe(
      'https://dart.fss.or.kr/dsaf001/main.do?rcpNo=20261223000001',
    );
  });
});
