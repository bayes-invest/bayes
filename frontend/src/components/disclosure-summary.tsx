import { dartUrl } from '@/lib/dart-url';
import type { DisclosureDetail, Fact } from '@/lib/disclosure-detail';
import { typeHelpOf } from '@/lib/type-help';
import { FitText } from './fit-text';
import { Help } from './help';

/** 공시의 사실: 머리말, 유형 도움말, 핵심 숫자, 원문 버튼 */
export function DisclosureSummary({ detail }: { detail: DisclosureDetail }) {
  const help = typeHelpOf(detail.typeName);
  return (
    <article className="px-gutter pt-6 pb-12 pc:py-16 pc:pr-18">
      <div className="flex items-baseline gap-2">
        <FitText
          as="h1"
          text={detail.corpName}
          minRem={1.375}
          className="min-w-0 truncate text-name font-heavy"
        />
        {detail.marketText && (
          <span className="flex-none text-label font-medium text-ink-secondary">
            {detail.marketText}
          </span>
        )}
      </div>
      <p className="mt-1 text-title font-heavy text-brand">
        {detail.typeName}
        {detail.correction && <span className="text-ink">{' 정정 공시'}</span>}
      </p>
      <p className="mt-1 text-label font-medium text-ink-secondary tabular-nums">
        {detail.filedAtText}
      </p>
      {help && (
        <Help title={help.question}>
          <p>{help.answer}</p>
        </Help>
      )}
      <Facts facts={detail.facts} />
      <a
        href={dartUrl(detail.rceptNo)}
        target="_blank"
        rel="noopener noreferrer"
        className="mt-8 flex min-h-14 items-center justify-center rounded-md bg-brand text-body font-heavy text-on-brand transition-colors duration-150 hover:bg-brand-strong active:bg-brand-strong pc:mt-10"
      >
        DART에서 원문 보기
      </a>
    </article>
  );
}

function Facts({ facts }: { facts: Fact[] }) {
  if (facts.length === 0) {
    return (
      <p className="mt-8 max-w-[30em] text-body pc:mt-10">
        이 공시의 금액과 조건을 읽지 못했어요. 원문에는 나와 있어요.
      </p>
    );
  }
  return (
    <dl className="mt-8 flex flex-wrap gap-x-4 gap-y-6 pc:mt-10">
      {facts.map((fact) => (
        <FactItem key={fact.label} fact={fact} />
      ))}
    </dl>
  );
}

function FactItem({ fact }: { fact: Fact }) {
  // 자금 목적이 여럿이면 숫자가 아니라 문장처럼 길어진다
  const long = fact.value === null && fact.text.includes(', ');
  const width = fact.key || long ? 'basis-full' : 'flex-[1_0_calc(50%-8px)]';
  return (
    <div className={`max-w-full ${width}`}>
      <dt className="text-label font-medium text-ink-secondary">{fact.label}</dt>
      {long ? (
        <dd className="mt-1 text-lead font-heavy">{fact.text}</dd>
      ) : (
        <FitText
          as="dd"
          text={fact.text}
          minRem={1.125}
          wrap
          className={`font-heavy whitespace-nowrap proportional-nums ${
            fact.key ? '-indent-[0.03em] text-key text-brand' : 'mt-1 text-title'
          }`}
        />
      )}
    </div>
  );
}
