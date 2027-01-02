import { FailureNotice } from './failure-notice';

export function LoadFailure() {
  return (
    <FailureNotice
      title="주요 공시"
      heading="공시 목록을 불러오지 못했어요"
      description="잠시 뒤 다시 확인해 주세요"
    />
  );
}
