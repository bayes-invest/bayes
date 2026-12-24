import type { ApiResponse } from './disclosures';

export type UpcomingClosure = {
  date: string;
  dateText: string;
  yearText: string | null;
  name: string;
  marketOnly: boolean;
};

export type MonthDay = {
  date: string;
  dayText: string;
  today: boolean;
  closure: boolean;
  weekend: boolean;
};

export type Closures = {
  date: string;
  reasonText: string | null;
  nextFilingDateText: string | null;
  upcoming: UpcomingClosure[];
  month: { leadingBlanks: number; days: MonthDay[] };
};

/** baseUrl이 비면 같은 출처를 부른다. 휴일 자료가 없으면 null. */
export async function fetchClosures(
  { baseUrl = '', date }: { baseUrl?: string; date: string },
  init: RequestInit,
): Promise<Closures | null> {
  const response = await fetch(`${baseUrl}/api/closures?${new URLSearchParams({ date })}`, init);
  if (!response.ok) throw new Error(`휴장일 응답 ${response.status}`);
  const { data }: ApiResponse<Closures | null> = await response.json();
  return data;
}
