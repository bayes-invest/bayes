/**
 * 로컬 화면 개발용 목업 API. npm run mock으로 띄우고 npm run dev가 BACKEND_URL로 부른다.
 * 회사와 공시는 지어낸 것이다. MOCK_CASE=empty는 공시가 없는 날, MOCK_CASE=error는 실패 응답.
 */
import { createServer } from 'node:http';

const PORT = Number(process.env.PORT ?? 8080);
const NEW_ITEM_EVERY_MS = 60_000;
const startedAt = Date.now();

const SAMPLES = [
  ['가나전자', '유상증자', '코스닥', true],
  ['다라화학', '자기주식 취득', '코스피', false],
  ['마바시스템', '단일판매, 공급계약', '코스닥', false],
  ['사아바이오', '무상증자', '코스닥', false],
  ['자차금융', '주식 소각', '코스피', false],
  ['카타파하홀딩스인터내셔널', '단일판매, 공급계약', '코스닥', true],
  ['거너테크', '전환사채 발행', '코스닥', false],
] as const;

function seoul(at: number) {
  const [date, time] = new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'Asia/Seoul',
    dateStyle: 'short',
    timeStyle: 'short',
  })
    .format(at)
    .split(' ');
  return { date, time };
}

function items(date: string) {
  const added = Math.floor((Date.now() - startedAt) / NEW_ITEM_EVERY_MS);
  return Array.from({ length: SAMPLES.length + added }, (_, index) => {
    const [corpName, typeLabel, marketText, correction] = SAMPLES[index % SAMPLES.length];
    return {
      rceptNo: `${date.replaceAll('-', '')}${String(index + 1).padStart(6, '0')}`,
      corpName,
      typeLabel,
      marketText,
      correction,
      seenAtText: seoul(startedAt + (index + 1 - SAMPLES.length) * NEW_ITEM_EVERY_MS).time,
    };
  }).reverse();
}

createServer((request, response) => {
  const url = new URL(request.url ?? '/', 'http://localhost');
  const send = (status: number, body: unknown) => {
    response.writeHead(status, { 'content-type': 'application/json; charset=utf-8' });
    response.end(JSON.stringify(body));
  };
  if (process.env.MOCK_CASE === 'error') return send(500, { status: 500, code: 'COM-999' });
  if (url.pathname !== '/api/disclosures') return send(404, { status: 404, code: 'COM-001' });

  const date = url.searchParams.get('date') ?? seoul(Date.now()).date;
  const [year, month, day] = date.split('-').map(Number);
  send(200, {
    data: {
      date,
      dateText: `${year}년 ${month}월 ${day}일`,
      items: process.env.MOCK_CASE === 'empty' ? [] : items(date),
    },
    meta: { asOf: new Date().toISOString(), disclaimer: '[DISCLAIMER_SHORT]' },
  });
}).listen(PORT, '127.0.0.1', () => console.log(`목업 API http://localhost:${PORT}`));
