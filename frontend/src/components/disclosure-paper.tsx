type Props = { broken?: boolean; className: string };

/** 상세나 목록을 보일 수 없는 상태를 나타내는 종이. 빈 종이는 없는 공시, broken은 읽다가 끊긴 공시다 */
export function DisclosurePaper({ broken = false, className }: Props) {
  return (
    <svg viewBox="0 0 150 184" aria-hidden="true" className={className}>
      <path d="M18 8h84l40 40v136H8V18A10 10 0 0 1 18 8Z" className="fill-page" />
      <path d="M102 8v30a10 10 0 0 0 10 10h30Z" className="fill-dot-muted" />
      <g className="stroke-[8] [stroke-linecap:round]">
        {broken && <path d="M34 78h82M34 102h46" className="stroke-brand" />}
        <path
          d={broken ? 'M100.5 102h16M34 126h50' : 'M34 78h82M34 102h82M34 126h50'}
          strokeDasharray=".1 16"
          className="stroke-dot-muted"
        />
      </g>
    </svg>
  );
}
