import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { loadDisclosureDetail } from './load-disclosure-detail';

const RCEPT_NO = '20260105000123';
const URL_OF_DETAIL = `http://localhost:8080/api/disclosures/${RCEPT_NO}`;
const SETTLED = 'max-age=300, public';
const UNSETTLED = 'no-store';

const fetchMock = vi.fn<typeof fetch>();
const detail = (corpName: string, cacheControl: string) =>
  Response.json(
    { data: { rceptNo: RCEPT_NO, corpName }, meta: { asOf: '', disclaimer: '[DISCLAIMER_SHORT]' } },
    { headers: { 'cache-control': cacheControl } },
  );
const loadedName = async () => (await loadDisclosureDetail(RCEPT_NO))?.data.corpName;

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => {
  vi.unstubAllGlobals();
  fetchMock.mockReset();
});

describe('REQ-WEB-29 굳은 상세 응답', () => {
  it('5분 캐시로 한 번만 부른다', async () => {
    fetchMock.mockResolvedValueOnce(detail('저장된 값', SETTLED));

    expect(await loadedName()).toBe('저장된 값');
    expect(fetchMock).toHaveBeenCalledOnce();
    expect(fetchMock.mock.calls[0][1]).toMatchObject({ next: { revalidate: 300 } });
  });
});

describe('REQ-WEB-04 곧 바뀔 상세 응답', () => {
  it('캐시를 거치지 않고 한 번 더 불러 새 값을 쓴다', async () => {
    fetchMock
      .mockResolvedValueOnce(detail('저장된 값', UNSETTLED))
      .mockResolvedValueOnce(detail('새 값', SETTLED));

    expect(await loadedName()).toBe('새 값');
    expect(fetchMock).toHaveBeenCalledTimes(2);
    const [url, init] = fetchMock.mock.calls[1];
    expect(url).toBe(URL_OF_DETAIL);
    expect(init).toMatchObject({ cache: 'no-store' });
    expect(init).not.toHaveProperty('next');
  });

  it('새 값도 곧 바뀔 상태면 더 부르지 않는다', async () => {
    fetchMock
      .mockResolvedValueOnce(detail('저장된 값', UNSETTLED))
      .mockResolvedValueOnce(detail('새 값', UNSETTLED));

    expect(await loadedName()).toBe('새 값');
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('다시 부르기가 500이면 첫 값을 쓴다', async () => {
    fetchMock
      .mockResolvedValueOnce(detail('저장된 값', UNSETTLED))
      .mockResolvedValueOnce(new Response(null, { status: 500 }));

    expect(await loadedName()).toBe('저장된 값');
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('다시 부르기가 시간 초과면 첫 값을 쓴다', async () => {
    fetchMock
      .mockResolvedValueOnce(detail('저장된 값', UNSETTLED))
      .mockRejectedValueOnce(new DOMException('시간 초과', 'TimeoutError'));

    expect(await loadedName()).toBe('저장된 값');
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('다시 불렀더니 없는 공시면 null이다', async () => {
    fetchMock
      .mockResolvedValueOnce(detail('저장된 값', UNSETTLED))
      .mockResolvedValueOnce(new Response(null, { status: 404 }));

    expect(await loadDisclosureDetail(RCEPT_NO)).toBeNull();
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });
});
