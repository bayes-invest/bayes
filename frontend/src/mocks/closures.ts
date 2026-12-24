/** 목업 휴장일. 날짜는 2026년과 2027년 특일 정보를 옮긴 것이고 화면 확인에만 쓴다. */
const CLOSURES: [date: string, name: string][] = [
  ['2026-01-01', '새해 첫날'],
  ['2026-02-16', '설날 연휴'],
  ['2026-02-17', '설날'],
  ['2026-02-18', '설날 연휴'],
  ['2026-03-02', '삼일절 대체공휴일'],
  ['2026-05-01', '노동절'],
  ['2026-05-05', '어린이날'],
  ['2026-05-25', '부처님오신날 대체공휴일'],
  ['2026-06-03', '전국동시지방선거'],
  ['2026-07-17', '제헌절'],
  ['2026-08-17', '광복절 대체공휴일'],
  ['2026-09-24', '추석 연휴'],
  ['2026-09-25', '추석'],
  ['2026-10-05', '개천절 대체공휴일'],
  ['2026-10-09', '한글날'],
  ['2026-12-25', '성탄절'],
  ['2026-12-31', '연말 휴장'],
  ['2027-01-01', '새해 첫날'],
  ['2027-02-08', '설날 연휴'],
  ['2027-02-09', '설날 대체공휴일'],
  ['2027-03-01', '삼일절'],
  ['2027-05-03', '노동절 대체공휴일'],
  ['2027-05-05', '어린이날'],
  ['2027-05-13', '부처님오신날'],
  ['2027-07-19', '제헌절 대체공휴일'],
  ['2027-08-16', '광복절 대체공휴일'],
  ['2027-09-14', '추석 연휴'],
  ['2027-09-15', '추석'],
  ['2027-09-16', '추석 연휴'],
  ['2027-10-04', '개천절 대체공휴일'],
  ['2027-10-11', '한글날 대체공휴일'],
  ['2027-12-27', '성탄절 대체공휴일'],
  ['2027-12-31', '연말 휴장'],
];

const YEAR_END = '연말 휴장';
const UPCOMING_COUNT = 5;
const DAY_MS = 86_400_000;

/** MOCK_DAY로 고르는 공시가 없는 날 */
export const MOCK_DAYS: Record<string, string> = {
  holiday: '2026-09-24',
  weekend: '2026-10-10',
  weekday: '2026-10-12',
  yearend: '2026-12-25',
  marketonly: '2026-12-31',
};

const at = (date: string) => new Date(`${date}T00:00:00Z`);
const iso = (time: number) => new Date(time).toISOString().slice(0, 10);
const weekday = (date: string) => '일월화수목금토'[at(date).getUTCDay()];
const isWeekend = (date: string) => [0, 6].includes(at(date).getUTCDay());
const text = (date: string) =>
  `${at(date).getUTCMonth() + 1}월 ${at(date).getUTCDate()}일 (${weekday(date)})`;

function reasonFor(date: string) {
  const name = CLOSURES.find(([closed]) => closed === date)?.[1];
  if (name && name !== YEAR_END) return name;
  return isWeekend(date) ? `${weekday(date)}요일` : null;
}

function monthOf(year: number, index: number) {
  const first = new Date(Date.UTC(year, index, 1));
  const month = first.toISOString().slice(0, 7);
  const lastDay = new Date(Date.UTC(year, index + 1, 0)).getUTCDate();
  return {
    month,
    monthText: `${first.getUTCFullYear()}년 ${first.getUTCMonth() + 1}월`,
    leadingBlanks: first.getUTCDay(),
    dayTexts: Array.from({ length: lastDay }, (_, day) => String(day + 1)),
    closures: CLOSURES.filter(([closed]) => closed.startsWith(month)).map(([closed, name]) => ({
      date: closed,
      dayText: `${at(closed).getUTCDate()}일`,
      name,
      marketOnly: name === YEAR_END,
    })),
  };
}

export function mockClosures(date: string) {
  const reasonText = reasonFor(date);
  let next = iso(at(date).getTime() + DAY_MS);
  while (reasonFor(next)) next = iso(at(next).getTime() + DAY_MS);

  const upcoming = CLOSURES.filter(([closed]) => closed > date).slice(0, UPCOMING_COUNT);
  return {
    date,
    reasonText,
    nextFilingDateText: reasonText && text(next),
    upcoming: upcoming.map(([closed, name], index) => {
      const before = upcoming[index - 1]?.[0] ?? date;
      const sameYear = closed.slice(0, 4) === before.slice(0, 4);
      return {
        date: closed,
        dateText: text(closed),
        yearText: sameYear ? null : `${closed.slice(0, 4)}년`,
        name,
        marketOnly: name === YEAR_END,
      };
    }),
    months: Array.from({ length: 24 }, (_, index) => monthOf(Number(date.slice(0, 4)), index)),
  };
}
