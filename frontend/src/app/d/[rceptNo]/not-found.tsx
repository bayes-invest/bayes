import { DisclosureNotFound } from '@/components/disclosure-not-found';

/** Next.js는 정상 상세에서도 이 컴포넌트를 미리 그린다. 여기서 목록을 부르면 상세 응답마다 실린다 */
export default function NotFound() {
  return <DisclosureNotFound />;
}
