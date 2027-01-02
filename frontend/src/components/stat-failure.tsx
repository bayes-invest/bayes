import { FailureNotice } from './failure-notice';

/** empty면 불러왔지만 보일 유형이 없는 것이다 */
export function StatFailure({ empty = false }: { empty?: boolean }) {
  return empty ? (
    <FailureNotice title="통계" heading="과거 통계가 없어요" />
  ) : (
    <FailureNotice
      title="통계"
      heading="과거 통계를 불러오지 못했어요"
      description="잠시 뒤 다시 확인해 주세요."
    />
  );
}
