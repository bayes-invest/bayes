import { describe, expect, it } from 'vitest';
import { typeHelpOf } from './type-help';

/** 백엔드 DetailTypeName이 만드는 이름. 그쪽을 바꾸면 여기와 type-help.ts도 바꾼다 */
const TYPE_NAMES = [
  '유상증자',
  '제3자배정 유상증자',
  '주주배정 유상증자',
  '일반공모 유상증자',
  '전환사채',
  '사모 전환사채',
  '공모 전환사채',
  '자기주식 취득',
  '자기주식 직접 취득',
  '자기주식 신탁 취득',
  '주식 소각',
  '무상증자',
  '공급계약',
  '대량보유',
];

describe('REQ-WEB-04 유형 도움말', () => {
  it.each(TYPE_NAMES)('%s의 도움말이 있다', (typeName) => {
    expect(typeHelpOf(typeName)).toBeDefined();
  });
});
