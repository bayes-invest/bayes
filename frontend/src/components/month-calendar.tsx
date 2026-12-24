import type { Closures, MonthDay } from '@/lib/closures';
import styles from './month-calendar.module.css';

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];

/** 오늘과 휴장일을 원으로 표시한 이번 달 달력 */
export function MonthCalendar({ month }: { month: Closures['month'] }) {
  return (
    <div
      className={`${styles.calendar} mt-6 tabular-nums pc:mt-0 pc:w-full pc:max-w-110 pc:justify-self-end`}
    >
      <table
        className={`${styles.days} w-full table-fixed border-collapse text-center leading-normal`}
      >
        <thead>
          <tr>
            {WEEKDAYS.map((weekday) => (
              <th
                key={weekday}
                scope="col"
                className="p-0 pb-1.5 text-note font-normal text-ink-secondary"
              >
                {weekday}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {weeksOf(month).map((week, index) => (
            <tr key={index}>
              {week.map((day, weekday) => (
                <td key={weekday} className="h-9.5 p-0">
                  {day && <DayCell {...day} />}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
      <p aria-hidden="true" className="mt-2.5 flex gap-4 text-note text-ink-secondary">
        <Legend dot="bg-brand">오늘</Legend>
        <Legend dot="bg-dot-muted">휴장일</Legend>
      </p>
    </div>
  );
}

function DayCell({ date, dayText, today, closure, weekend }: MonthDay) {
  const look = today
    ? 'bg-brand font-heavy text-on-brand'
    : closure
      ? 'bg-dot-muted font-bold'
      : weekend
        ? 'text-ink-secondary'
        : 'font-bold';
  return (
    <time
      dateTime={date}
      aria-current={today ? 'date' : undefined}
      className={`${styles.day} mx-auto grid place-items-center rounded-full ${look}`}
    >
      <span>
        {dayText}
        {closure && <span className="sr-only"> 휴장일</span>}
      </span>
    </time>
  );
}

function Legend({ dot, children }: { dot: string; children: string }) {
  return (
    <span className="flex items-center gap-1.5">
      <i className={`size-3 rounded-full ${dot}`} />
      {children}
    </span>
  );
}

function weeksOf({ leadingBlanks, days }: Closures['month']): (MonthDay | null)[][] {
  const cells = [...Array<null>(leadingBlanks).fill(null), ...days];
  return Array.from({ length: Math.ceil(cells.length / WEEKDAYS.length) }, (_, week) =>
    Array.from(WEEKDAYS, (_, weekday) => cells[week * WEEKDAYS.length + weekday] ?? null),
  );
}
