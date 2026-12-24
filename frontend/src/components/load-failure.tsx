'use client';

import { useRouter } from 'next/navigation';
import { useRefresh } from '@/lib/use-refresh';
import { NoticeSheet } from './notice-sheet';

/** 서버가 목록을 다시 읽을 때까지 페이지를 새로 그린다. 면책 문구도 그때 함께 온다. */
export function LoadFailure() {
  const { refresh } = useRouter();
  useRefresh(refresh);

  return <NoticeSheet>공시 목록을 불러오지 못했어요. 잠시 뒤 다시 확인해 주세요</NoticeSheet>;
}
