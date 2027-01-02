/** 주가 데이터 출처 (REQ-DATA-15) */
export function PriceSource({ className }: { className: string }) {
  const link = 'underline underline-offset-3 hover:text-brand';
  return (
    <p className={`text-note font-medium text-ink-secondary ${className}`}>
      주가 데이터: 금융위원회{' '}
      <a className={link} href="https://www.data.go.kr/data/15094808/openapi.do">
        주식시세정보
      </a>
      ,{' '}
      <a className={link} href="https://www.data.go.kr/data/15094807/openapi.do">
        지수시세정보
      </a>{' '}
      (공공데이터포털, 공공누리 제1유형)
    </p>
  );
}
