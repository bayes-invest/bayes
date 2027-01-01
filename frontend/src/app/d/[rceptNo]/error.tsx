'use client';

import { useParams } from 'next/navigation';
import { DisclosureUnavailable, Way, WaySheet } from '@/components/disclosure-unavailable';
import { dartUrl } from '@/lib/dart-url';

/** 상세를 불러오지 못했을 때. 접수번호는 주소에 있어 원문으로는 갈 수 있다 */
export default function DisclosureError() {
  const { rceptNo } = useParams<{ rceptNo: string }>();

  return (
    <DisclosureUnavailable
      title="공시를 불러오지 못했어요"
      description="잠시 뒤 다시 확인해 주세요"
      broken
    >
      <WaySheet>
        <Way href={dartUrl(rceptNo)}>DART에서 원문 보기</Way>
        <Way href="/">주요 공시 보기</Way>
      </WaySheet>
    </DisclosureUnavailable>
  );
}
