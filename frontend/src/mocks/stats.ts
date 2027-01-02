/** 통계 화면 목업. 모두 지어낸 숫자다. 상태는 MOCK_STATS=error, empty, nonotice, mixed로 고른다 */
const WINDOWS = [0, 1, 5, 20];

type Sample = [
  type: string,
  sub: string | null,
  name: string,
  mean: number[],
  median: number[],
  count: number[],
];

const SAMPLES: Sample[] = [
  [
    'RIGHTS_ISSUE',
    'THIRD_PARTY',
    '제3자배정 유상증자',
    [2.4, 3.3, 2.6, 0.9],
    [0.3, 0.4, -0.7, -3.4],
    [615, 614, 612, 603],
  ],
  [
    'RIGHTS_ISSUE',
    'SHAREHOLDER',
    '주주배정 유상증자',
    [-1.1, -13.8, -13.2, -14.6],
    [-0.9, -15.2, -14.4, -16.1],
    [142, 142, 141, 139],
  ],
  [
    'RIGHTS_ISSUE',
    'PUBLIC',
    '일반공모 유상증자',
    [0.7, -4.6, -5, -7.1],
    [-0.4, -5.3, -6.2, -9.3],
    [46, 46, 45, 44],
  ],
  [
    'CB_ISSUE',
    'PRIVATE',
    '사모 전환사채',
    [0.9, 0.7, -0.1, -2.3],
    [-0.2, -0.6, -1.9, -5.2],
    [824, 822, 818, 806],
  ],
  [
    'BUYBACK',
    'DIRECT',
    '자기주식 직접 취득',
    [2.1, 4.4, 5.6, 6.3],
    [1.3, 3.2, 3.9, 4.1],
    [540, 540, 538, 531],
  ],
  [
    'BUYBACK',
    'TRUST',
    '자기주식 신탁 취득',
    [1.9, 3.9, 5.2, 5.9],
    [1.2, 2.9, 3.6, 3.8],
    [903, 902, 899, 889],
  ],
  [
    'STOCK_CANCEL',
    null,
    '주식 소각',
    [0.8, 1.4, 0.3, 0],
    [0.4, 0.7, -0.2, -1],
    [561, 560, 557, 548],
  ],
  ['BONUS_ISSUE', null, '무상증자', [5.1, 7, 7.6, 9.9], [2.6, 4.8, 5.3, 4.6], [177, 177, 176, 173]],
  [
    'SUPPLY_CONTRACT',
    null,
    '공급계약',
    [1.1, 1.2, 0.7, -0.2],
    [0.4, 0.5, -0.3, -1.8],
    [2974, 2970, 2958, 2915],
  ],
  [
    'MAJOR_STAKE',
    null,
    '대량보유',
    [0, -0.1, -0.4, -1.2],
    [-0.1, -0.2, -0.9, -2.5],
    [28740, 28702, 28611, 28304],
  ],
];

const KOSPI = { scale: 0.72, share: 0.3 };
const KOSDAQ = { scale: 1.11, share: 0.7 };
const WHOLE = { scale: 1, share: 1 };

const round = (value: number) => Math.round(value * 10) / 10;

function percentText(value: number) {
  const sign = value > 0 ? '+' : '−';
  return `${value === 0 ? '' : sign}${Math.abs(value).toFixed(1)}%`;
}

function windows(
  [, , , mean, median, count]: Sample,
  { scale, share }: typeof WHOLE,
  replaced: number[],
) {
  return WINDOWS.map((win, index) => {
    const allMarketBasis = replaced.includes(win);
    const scaled = (values: number[]) => round(values[index] * (allMarketBasis ? 1 : scale));
    // API는 30건 미만을 내려 주지 않는다
    const sampleN = allMarketBasis ? count[index] : Math.max(30, Math.round(count[index] * share));
    return {
      win,
      sampleN,
      sampleText: `${sampleN.toLocaleString('ko-KR')}건`,
      allMarketBasis,
      mean: scaled(mean) / 100,
      meanText: percentText(scaled(mean)),
      median: scaled(median) / 100,
      medianText: percentText(scaled(median)),
    };
  });
}

/** 일반공모 유상증자는 코스피 표본이 모자라다. mixed면 두 기간만 모자라다 */
export function mockStats(mode = '') {
  const types = SAMPLES.map((sample) => {
    const [type, sub, name] = sample;
    const short = mode === 'mixed' ? [5, 20] : WINDOWS;
    return {
      type,
      sub,
      name,
      periodText: '2021년~2025년',
      markets: [
        { market: 'ALL', windows: windows(sample, WHOLE, []) },
        { market: 'KOSPI', windows: windows(sample, KOSPI, sub === 'PUBLIC' ? short : []) },
        { market: 'KOSDAQ', windows: windows(sample, KOSDAQ, []) },
      ],
    };
  });
  const empty = mode === 'empty';
  return {
    periodText: empty ? null : '2021년~2025년',
    types: empty ? [] : types,
    statNotice: mode === 'nonotice' ? null : '[STAT_NOTICE]',
  };
}
