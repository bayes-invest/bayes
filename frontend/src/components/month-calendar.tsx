import { useRef, useState } from 'react';
import type { ClosureMonth } from '@/lib/closures';
import styles from './month-calendar.module.css';

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];
/** 달을 넘겨도 아래 내용이 움직이지 않게 가장 긴 달에 맞춘다 */
const WEEKS = 6;

type Props = { today: string; months: ClosureMonth[] };

/** 이번 달에서 시작해 앞뒤로 넘기는 달력. 오늘과 휴장일을 원으로 표시한다 */
export function MonthCalendar({ today, months }: Props) {
  const thisMonth = months.findIndex(({ month }) => today.startsWith(month));
  const [shown, setShown] = useState(thisMonth);
  const previous = useRef<HTMLButtonElement>(null);
  const month = months[shown];

  return (
    <div className={`${styles.calendar} tabular-nums`}>
      <div className="mb-2 flex min-h-11 flex-wrap items-center">
        <p aria-live="polite" className="mr-auto min-w-30 text-lead leading-normal font-heavy">
          {month.monthText}
        </p>
        <div className="ml-auto flex">
          {/* 이번 달에서도 자리를 비워 둬 화살표가 움직이지 않는다 */}
          <button
            type="button"
            style={{ visibility: shown === thisMonth ? 'hidden' : 'visible' }}
            onClick={() => {
              setShown(thisMonth);
              previous.current?.focus();
            }}
            className="min-h-11 shrink-0 cursor-pointer rounded-sm px-3 text-label font-bold whitespace-nowrap text-brand transition-colors duration-150 hover:bg-panel-pressed active:bg-panel-strong-pressed active:duration-0"
          >
            오늘
          </button>
          <Arrow
            ref={previous}
            label="이전 달"
            path="M12.5 4 6.5 10l6 6"
            disabled={shown === 0}
            onClick={() => setShown(shown - 1)}
          />
          <Arrow
            label="다음 달"
            path="M7.5 4l6 6-6 6"
            disabled={shown === months.length - 1}
            onClick={() => setShown(shown + 1)}
          />
        </div>
      </div>
      <Days today={today} month={month} />
      <Legend today={today} month={month} />
    </div>
  );
}

type ArrowProps = {
  ref?: React.Ref<HTMLButtonElement>;
  label: string;
  path: string;
  disabled: boolean;
  onClick: () => void;
};

/** 끝에 닿아도 초점을 잃지 않게 disabled 대신 aria-disabled를 쓴다 */
function Arrow({ ref, label, path, disabled, onClick }: ArrowProps) {
  return (
    <button
      ref={ref}
      type="button"
      aria-label={label}
      aria-disabled={disabled}
      onClick={disabled ? undefined : onClick}
      className="grid size-11 shrink-0 cursor-pointer place-items-center rounded-sm transition-colors duration-150 last:-mr-2 hover:bg-panel-pressed active:bg-panel-strong-pressed active:duration-0 aria-disabled:cursor-default aria-disabled:bg-transparent aria-disabled:text-dot-muted"
    >
      <svg
        viewBox="0 0 20 20"
        fill="none"
        stroke="currentColor"
        strokeWidth="2"
        strokeLinecap="round"
        strokeLinejoin="round"
        aria-hidden="true"
        className="size-5"
      >
        <path d={path} />
      </svg>
    </button>
  );
}

function Days({ today, month }: { today: string; month: ClosureMonth }) {
  return (
    <table
      className={`${styles.days} w-full table-fixed border-collapse text-center leading-normal`}
    >
      <thead>
        <tr>
          {WEEKDAYS.map((weekday) => (
            <th
              key={weekday}
              scope="col"
              className="p-0 pb-1.5 text-note leading-normal font-medium text-ink-secondary"
            >
              {weekday}
            </th>
          ))}
        </tr>
      </thead>
      <tbody>
        {weeksOf(month).map((week, index) => (
          <tr key={index}>
            {week.map((dayText, weekday) => (
              <td key={weekday} className="h-9.5 p-0 pc:h-13">
                {dayText && (
                  <DayCell
                    dayText={dayText}
                    date={`${month.month}-${dayText.padStart(2, '0')}`}
                    today={today}
                    month={month}
                    weekend={weekday === 0 || weekday === WEEKDAYS.length - 1}
                  />
                )}
              </td>
            ))}
          </tr>
        ))}
      </tbody>
    </table>
  );
}

type DayCellProps = {
  dayText: string;
  date: string;
  today: string;
  month: ClosureMonth;
  weekend: boolean;
};

function DayCell({ dayText, date, today, month, weekend }: DayCellProps) {
  const closed = month.closures.some((closure) => closure.date === date);
  const look =
    date === today
      ? 'bg-brand font-heavy text-on-brand'
      : closed
        ? 'bg-dot-muted font-bold'
        : weekend
          ? 'font-medium text-ink-secondary'
          : 'font-bold';
  return (
    <time
      dateTime={date}
      aria-current={date === today ? 'date' : undefined}
      className={`${styles.day} mx-auto grid place-items-center rounded-full ${look}`}
    >
      <span>
        {dayText}
        {closed && <span className="sr-only"> 휴장일</span>}
      </span>
    </time>
  );
}

/** 오늘 쉬는 이유는 본문에 나온다. 이유로 쓰지 않는 연말 휴장일만 오늘이어도 이름을 쓴다 */
function Legend({ today, month }: { today: string; month: ClosureMonth }) {
  const closures = month.closures.filter(({ date, marketOnly }) => date !== today || marketOnly);
  const hasToday = today.startsWith(month.month);
  return (
    <ul
      role="list"
      className="mt-2.5 flex min-h-11.5 flex-wrap content-start gap-x-4 gap-y-1 text-note leading-normal font-medium text-ink-secondary"
    >
      {hasToday && <LegendItem dot="bg-brand">오늘</LegendItem>}
      {closures.map(({ date, dayText, name, marketOnly }) => (
        <LegendItem key={date} dot="bg-dot-muted">
          {dayText} {name}
          {marketOnly && date === today && ' (주식시장만 쉬고 공시는 올라와요)'}
        </LegendItem>
      ))}
      {!hasToday && closures.length === 0 && <li>휴장일이 없는 달이에요</li>}
    </ul>
  );
}

function LegendItem({ dot, children }: { dot: string; children: React.ReactNode }) {
  return (
    <li className="flex items-center gap-1.5">
      <i aria-hidden="true" className={`size-3 shrink-0 rounded-full ${dot}`} />
      <span>{children}</span>
    </li>
  );
}

function weeksOf({ leadingBlanks, dayTexts }: ClosureMonth): (string | null)[][] {
  const cells = [...Array<null>(leadingBlanks).fill(null), ...dayTexts];
  return Array.from({ length: WEEKS }, (_, week) =>
    Array.from(WEEKDAYS, (_, weekday) => cells[week * WEEKDAYS.length + weekday] ?? null),
  );
}
