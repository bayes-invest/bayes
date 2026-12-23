export type DisclosureItem = {
  rceptNo: string;
  corpName: string;
  typeLabel: string | null;
  marketText: string | null;
  correction: boolean;
  seenAtText: string | null;
};

/** date는 yyyy-MM-dd, items는 최신순 */
export type DisclosureList = { date: string; items: DisclosureItem[] };

export type DisclosureListView = DisclosureList & { dateText: string };

export type ApiResponse<T> = { data: T; meta: { asOf: string; disclaimer: string } };

/** baseUrl이 비면 같은 출처를 부른다. date를 빼면 서버의 오늘이다. */
export async function fetchImportantDisclosures(
  { baseUrl = '', date }: { baseUrl?: string; date?: string },
  init: RequestInit,
): Promise<ApiResponse<DisclosureListView>> {
  const query = new URLSearchParams({ important: 'true', ...(date && { date }) });
  const response = await fetch(`${baseUrl}/api/disclosures?${query}`, init);
  if (!response.ok) throw new Error(`공시 목록 응답 ${response.status}`);
  return response.json();
}
