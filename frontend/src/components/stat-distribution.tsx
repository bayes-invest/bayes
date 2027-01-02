import type { StatMeasure } from '@/lib/disclosure-detail';
import styles from './stat-distribution.module.css';

const BINS_PER_SIDE = 4;

type Bin = StatMeasure['bins'][number];

type Props = {
  bins: Bin[];
  /** 막대가 가득 차는 구간 */
  fullest: Bin;
  marketRelative: boolean;
  /** 기간이나 시장 대비를 바꾼 뒤인지. 0건이던 구간의 막대가 0에서 늘어난다 */
  changed: boolean;
};

/** 가장 긴 구간 이름. 시장 대비를 켜고 꺼도 막대가 밀리지 않게 이 너비를 비워 둔다 */
const LONGEST_NAME = '15%p 넘게';

/** 구간별 건수. 표를 겸하므로 숫자를 따로 적은 표를 두지 않는다 (REQ-WEB-16) */
export function StatDistribution({ bins, fullest, marketRelative, changed }: Props) {
  const unit = marketRelative ? '%p' : '%';
  const names = [
    `15${unit} 넘게`,
    `10~15${unit}`,
    `5~10${unit}`,
    `0~5${unit}`,
    `0~5${unit}`,
    `5~10${unit}`,
    `10~15${unit}`,
    `15${unit} 이상`,
  ];
  const rows = bins.map((bin, index) => ({ ...bin, name: names[index] }));
  const sides = [
    { title: '하락', rows: rows.slice(0, BINS_PER_SIDE) },
    { title: '상승', rows: rows.slice(BINS_PER_SIDE) },
  ];

  return (
    <div className={`mt-8 pc:mt-10 ${styles.rows}`}>
      <table className="text-label tabular-nums">
        <caption className="sr-only">구간마다 공시가 몇 건이었는지 세었어요</caption>
        {sides.map((side) => (
          <tbody key={side.title}>
            <tr className={styles.group}>
              <th scope="rowgroup" colSpan={3} className="text-left font-heavy">
                {marketRelative ? `시장 대비 ${side.title}` : side.title}
              </th>
            </tr>
            {/* 시장 대비를 켜면 이름이 바뀌므로 차례를 key로 써야 막대가 이어서 움직인다 */}
            {side.rows.map(({ name, count, countText }, index) => (
              <tr key={index} className={styles.row}>
                <th scope="row" data-hold={LONGEST_NAME} className={`font-medium ${styles.name}`}>
                  {name}
                </th>
                <td>
                  {count > 0 && (
                    <span
                      className={`bg-brand ${styles.bar} ${changed ? styles.grow : ''}`}
                      style={{ width: `${(count / fullest.count) * 100}%` }}
                    />
                  )}
                </td>
                <td data-hold={fullest.countText} className={`font-heavy ${styles.count}`}>
                  {countText}
                </td>
              </tr>
            ))}
          </tbody>
        ))}
      </table>
    </div>
  );
}
