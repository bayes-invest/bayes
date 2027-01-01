/** 상세 화면 목업. 통계를 보일 수 없는 상태는 MOCK_DETAIL=small, mixed, unread, reading(원문을 읽는 중), error, partial, nonotice로, 상세 API 실패는 fail로 고른다 */
type Item = {
  rceptNo: string;
  corpName: string;
  typeLabel: string;
  marketText: string;
  correction: boolean;
  seenAtText: string;
};

const fact = (label: string, value: number | null, text: string, key = false) => ({
  label,
  value,
  text,
  key,
});

const TYPES: Record<string, { typeName: string; facts: ReturnType<typeof fact>[] }> = {
  유상증자: {
    typeName: '제3자배정 유상증자',
    facts: [
      fact('조달 금액', 30_000_000_000, '300억 원', true),
      fact('시가총액 대비', 12.4, '12.4%'),
      fact('자금 목적', null, '시설 자금'),
    ],
  },
  '전환사채 발행': {
    typeName: '사모 전환사채',
    facts: [
      fact('발행 금액', 8_000_000_000, '80억 원', true),
      fact('시가총액 대비', 5.1, '5.1%'),
      fact('전환가액', 4120, '4,120원'),
    ],
  },
  '자기주식 취득': {
    typeName: '자기주식 신탁 취득',
    facts: [
      fact('취득 예정 금액', 3_601_200_000_000, '3조 6,012억 원', true),
      fact('시가총액 대비', 0.9, '0.9%'),
    ],
  },
  '주식 소각': {
    typeName: '주식 소각',
    facts: [
      fact('소각 금액', 12_050_000_000, '120.5억 원', true),
      fact('소각 주식 수(보통주)', 1_234_567, '1,234,567주'),
      fact('소각 주식 수(종류주)', 12_000, '12,000주'),
    ],
  },
  무상증자: {
    typeName: '무상증자',
    facts: [fact('1주당 배정 주식 수(보통주)', 0.5, '0.5주', true)],
  },
  '단일판매, 공급계약': {
    typeName: '공급계약',
    facts: [
      fact('계약 금액', 45_600_000_000, '456억 원', true),
      fact('최근 매출액 대비', 23.7, '23.7%'),
    ],
  },
};

const measure = ([meanText, medianText, positiveText]: string[], counts: number[]) => ({
  meanText,
  medianText,
  positiveText,
  bins: counts.map((count) => ({ count, countText: `${count}건` })),
});

const WINDOWS = [
  {
    win: 0,
    sampleText: '615건',
    priceChange: measure(['+0.6%', '−0.1%', '49%'], [9, 18, 62, 224, 203, 66, 19, 14]),
    marketRelative: measure(['+0.6%p', '−0.1%p', '49%'], [8, 17, 60, 225, 207, 65, 19, 14]),
  },
  {
    win: 1,
    sampleText: '614건',
    priceChange: measure(['+1.1%', '−0.3%', '46%'], [21, 34, 88, 185, 163, 74, 24, 25]),
    marketRelative: measure(['+1.2%p', '−0.2%p', '48%'], [19, 33, 85, 182, 170, 76, 24, 25]),
  },
  {
    win: 5,
    sampleText: '612건',
    priceChange: measure(['+1.5%', '−0.8%', '45%'], [48, 56, 97, 131, 112, 72, 39, 57]),
    marketRelative: measure(['+1.8%p', '−0.6%p', '46%'], [41, 52, 94, 141, 118, 71, 38, 57]),
  },
  {
    win: 20,
    sampleText: '603건',
    priceChange: measure(['+0.4%', '−2.9%', '43%'], [109, 71, 82, 79, 70, 58, 45, 89]),
    marketRelative: measure(['+0.9%p', '−2.2%p', '44%'], [92, 73, 86, 85, 76, 59, 43, 89]),
  },
].map((window) => ({ ...window, periodText: '2021년~2025년', allMarketBasis: window.win === 20 }));

const small = (win: number, sampleText: string) => ({
  win,
  sampleText,
  periodText: null,
  allMarketBasis: false,
  priceChange: null,
  marketRelative: null,
});

export function mockDetail(item: Item, mode = '') {
  const { rceptNo, corpName, marketText, correction, seenAtText } = item;
  const [, year, month, day] = /^(\d{4})(\d{2})(\d{2})/.exec(rceptNo) ?? [];
  const detail = {
    rceptNo,
    corpName,
    marketText,
    correction,
    filedAtText: `${year}년 ${Number(month)}월 ${Number(day)}일 ${seenAtText}`,
    ...TYPES[item.typeLabel],
    stats: { reason: null as string | null, windows: WINDOWS as object[] } as object | null,
    statNotice: '[STAT_NOTICE]',
  };
  const rightsIssue = { ...TYPES['유상증자'], typeName: '유상증자' };
  switch (mode) {
    case 'small':
      return {
        ...detail,
        ...TYPES['전환사채 발행'],
        typeName: '공모 전환사채',
        stats: { reason: 'SMALL_SAMPLE', windows: [0, 1, 5, 20].map((win) => small(win, '3건')) },
      };
    case 'mixed':
      return { ...detail, ...rightsIssue, stats: { reason: 'MIXED', windows: [] } };
    case 'unread':
    case 'reading':
      return { ...detail, ...rightsIssue, facts: [], stats: { reason: 'UNREAD', windows: [] } };
    case 'error':
      return { ...detail, stats: null };
    case 'partial':
      return {
        ...detail,
        stats: { reason: null, windows: [...WINDOWS.slice(0, 3), small(20, '29건')] },
      };
    case 'nonotice':
      return { ...detail, statNotice: null };
    default:
      return detail;
  }
}
