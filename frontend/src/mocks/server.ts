/**
 * 로컬 화면 개발용 목업 API. npm run mock으로 띄우고 npm run dev가 BACKEND_URL로 부른다.
 * 회사와 공시는 지어낸 것이다. 하루 중앙값인 36건이고 1분마다 한 건씩 는다.
 * MOCK_CASE=busy는 가장 많은 날(101건), empty는 공시가 없는 날, error는 실패 응답.
 * empty일 때 MOCK_DAY=holiday, weekend, weekday, yearend로 그날을 고르고, unknown이면 휴일 자료가 없다.
 * 상세 화면의 통계가 없는 상태는 MOCK_DETAIL(details.ts), 통계 화면의 상태는 MOCK_STATS(stats.ts)로 고른다.
 */
import { createServer } from 'node:http';
import { MOCK_DAYS, mockClosures } from './closures.ts';
import { mockDetail } from './details.ts';
import { mockStats } from './stats.ts';

const PORT = Number(process.env.PORT ?? 8080);
const NEW_ITEM_EVERY_MS = 60_000;
const startedAt = Date.now();

/** 최신순 */
const SAMPLES: [string, string, string, boolean, string][] = [
  ['다라화학', '자기주식 취득', '코스피', false, '17:31'],
  ['가나전자', '유상증자', '코스닥', true, '17:31'],
  ['카타파하홀딩스인터내셔널코리아', '단일판매, 공급계약', '코스닥', true, '17:31'],
  ['마바시스템', '단일판매, 공급계약', '코스닥', false, '17:12'],
  ['사아바이오', '무상증자', '코스닥', false, '16:58'],
  ['자차금융지주', '주식 소각', '코스피', false, '16:40'],
  ['거너테크', '전환사채 발행', '코스닥', false, '16:40'],
  ['러머산업', '단일판매, 공급계약', '코스피', true, '16:40'],
  ['버서제약', '유상증자', '코스닥', true, '16:22'],
  ['어저', '단일판매, 공급계약', '코스닥', false, '16:22'],
  ['처커소프트', '전환사채 발행', '코스닥', true, '16:05'],
  ['터퍼에너지', '자기주식 취득', '코스피', false, '15:52'],
  ['허고로보틱스', '단일판매, 공급계약', '코스닥', false, '15:52'],
  ['노도건설', '단일판매, 공급계약', '코스피', true, '15:52'],
  ['로모네트웍스', '주식 소각', '코스닥', false, '15:47'],
  ['보소머티리얼즈', '유상증자', '코스닥', true, '15:41'],
  ['조초중공업', '단일판매, 공급계약', '코스피', false, '15:36'],
  ['코토반도체', '전환사채 발행', '코스닥', true, '15:36'],
  ['포호식품', '자기주식 취득', '코스피', false, '15:12'],
  ['구누디스플레이', '단일판매, 공급계약', '코스닥', true, '14:48'],
  ['두루모빌리티', '단일판매, 공급계약', '코스닥', false, '14:31'],
  ['무부헬스케어', '유상증자', '코스닥', true, '14:31'],
  ['수우전선', '단일판매, 공급계약', '코스피', true, '13:52'],
  ['주추게임즈', '무상증자', '코스닥', false, '13:40'],
  ['쿠투해운', '단일판매, 공급계약', '코스피', false, '13:07'],
  ['푸후케미칼', '전환사채 발행', '코스닥', true, '11:26'],
  ['그느정밀', '단일판매, 공급계약', '코스닥', true, '11:26'],
  ['드르통신', '자기주식 취득', '코스피', false, '11:26'],
  ['므브엔터', '유상증자', '코스닥', true, '10:45'],
  ['스으물산', '단일판매, 공급계약', '코스피', false, '10:33'],
  ['즈츠인프라', '단일판매, 공급계약', '코스닥', true, '10:12'],
  ['크트제지', '주식 소각', '코스피', false, '09:58'],
  ['프흐로직스', '단일판매, 공급계약', '코스닥', true, '09:33'],
  ['기니솔루션', '전환사채 발행', '코스닥', false, '09:33'],
  ['디리철강', '단일판매, 공급계약', '코스피', true, '08:58'],
  ['미비캐피탈', '유상증자', '코스닥', true, '08:41'],
];
const NEW_CORPS = ['오조반도체', '고노전기', '초코식품', '토포헬스케어', '호구모빌리티'];
const BUSY_COUNT = 101;

function seoulDate(at: number) {
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' }).format(at);
}

function dayItems() {
  const count = process.env.MOCK_CASE === 'busy' ? BUSY_COUNT : SAMPLES.length;
  return Array.from({ length: count }, (_, index) => SAMPLES[index % SAMPLES.length]).sort((a, b) =>
    b[4].localeCompare(a[4]),
  );
}

function newItems(): typeof SAMPLES {
  const added = Math.floor((Date.now() - startedAt) / NEW_ITEM_EVERY_MS);
  return Array.from({ length: added }, (_, index) => {
    const [, typeLabel, marketText, correction] = SAMPLES[index % SAMPLES.length];
    const minute = String((32 + index) % 60).padStart(2, '0');
    const hour = 17 + Math.floor((32 + index) / 60);
    const corpName = NEW_CORPS[index % NEW_CORPS.length];
    return [corpName, typeLabel, marketText, correction, `${hour}:${minute}`];
  }).reverse() as typeof SAMPLES;
}

function items(date: string) {
  const all = [...newItems(), ...dayItems()];
  return all.map(([corpName, typeLabel, marketText, correction, seenAtText], index) => ({
    rceptNo: `${date.replaceAll('-', '')}${String(all.length - index).padStart(6, '0')}`,
    corpName,
    typeLabel,
    marketText,
    correction,
    seenAtText,
  }));
}

createServer((request, response) => {
  const url = new URL(request.url ?? '/', 'http://localhost');
  const send = (status: number, body: unknown) => {
    response.writeHead(status, { 'content-type': 'application/json; charset=utf-8' });
    response.end(JSON.stringify(body));
  };
  if (process.env.MOCK_CASE === 'error') return send(500, { status: 500, code: 'COM-999' });
  const mockDay = process.env.MOCK_DAY ?? '';
  const meta = { asOf: new Date().toISOString(), disclaimer: '[DISCLAIMER_SHORT]' };
  const requested = url.searchParams.get('date') ?? seoulDate(Date.now());
  if (url.pathname === '/api/closures')
    return send(200, { data: mockDay === 'unknown' ? null : mockClosures(requested), meta });
  if (url.pathname === '/api/stats')
    return process.env.MOCK_STATS === 'error'
      ? send(500, { status: 500, code: 'COM-999' })
      : send(200, { data: mockStats(process.env.MOCK_STATS), meta });
  const rceptNo = /^\/api\/disclosures\/(\d{14})$/.exec(url.pathname)?.[1];
  const item = rceptNo && items(rceptNo.slice(0, 8)).find((each) => each.rceptNo === rceptNo);
  if (item && process.env.MOCK_DETAIL === 'fail')
    return send(500, { status: 500, code: 'COM-999' });
  if (item) {
    const unsettled = ['error', 'reading'].includes(process.env.MOCK_DETAIL ?? '');
    response.setHeader('cache-control', unsettled ? 'no-store' : 'max-age=300, public');
    return send(200, { data: mockDetail(item, process.env.MOCK_DETAIL), meta });
  }
  if (url.pathname !== '/api/disclosures') return send(404, { status: 404, code: 'COM-001' });

  const date = MOCK_DAYS[mockDay] ?? requested;
  const [year, month, day] = date.split('-').map(Number);
  send(200, {
    data: {
      date,
      dateText: `${year}년 ${month}월 ${day}일`,
      items: process.env.MOCK_CASE === 'empty' ? [] : items(date),
    },
    meta,
  });
}).listen(PORT, '127.0.0.1', () => console.log(`목업 API http://localhost:${PORT}`));
