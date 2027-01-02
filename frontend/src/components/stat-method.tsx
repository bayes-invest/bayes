type Props = {
  /** 둘러싼 제목의 단계에 맞춘다 */
  as: 'h2' | 'h3';
  className?: string;
};

/** 모든 유형에 해당하는 계산 방법과 한계 (REQ-WEB-41) */
export function StatMethod({ as: Heading, className = '' }: Props) {
  return (
    <section className={`mt-8 pc:mt-10 ${className}`}>
      <Heading className="text-body font-heavy">계산 방법과 한계</Heading>
      <ul role="list" className="mt-2 space-y-2 text-label text-pretty">
        <li>같은 기간에 다른 주요 공시가 겹친 공시와 거래가 멈춘 날이 낀 공시는 뺐어요.</li>
        <li>평균은 가장 크고 작은 1%를 경계값으로 바꿔 계산했어요.</li>
        <li>1일, 5일, 20일은 주식시장이 열린 날만 세요.</li>
      </ul>
    </section>
  );
}
