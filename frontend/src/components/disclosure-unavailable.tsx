import Link from 'next/link';
import type { ReactNode } from 'react';
import { DisclosurePaper } from './disclosure-paper';
import { SiteFooter } from './site-footer';
import { SiteHeader } from './site-header';

type Props = {
  title: string;
  description?: string;
  /** 읽다가 끊긴 종이를 보인다 */
  broken?: boolean;
  disclaimer?: string;
  children: ReactNode;
};

/** 상세를 보일 수 없을 때의 화면. 옅은 구역에 안내를, 그 아래에 다음으로 갈 곳을 둔다 */
export function DisclosureUnavailable({ title, description, broken, disclaimer, children }: Props) {
  return (
    <div className="flex min-h-dvh flex-col">
      <SiteHeader pinned="full" />
      <main className="flex flex-1 flex-col">
        <div className="flex items-end justify-between gap-4 bg-panel px-gutter pc:mx-gutter pc:mt-6 pc:min-h-60 pc:overflow-hidden pc:rounded-lg pc:pr-18 pc:pl-12">
          <div className="min-w-0 self-center pt-4 pb-6 pc:py-6">
            <h1 className="text-title font-heavy text-balance">{title}</h1>
            {description && (
              <p className="mt-2 text-label font-medium text-ink-secondary">{description}</p>
            )}
          </div>
          <DisclosurePaper
            broken={broken}
            className="mr-2 h-[108px] w-[104px] flex-none max-[19.9em]:hidden narrow:mr-0 narrow:h-[92px] narrow:w-[88px] pc:mr-0 pc:h-47.5 pc:w-45"
          />
        </div>
        {children}
      </main>
      <SiteFooter disclaimer={disclaimer} />
    </div>
  );
}

/** 갈 곳을 한 줄씩 둔 목록 */
export function Ways({ children }: { children: ReactNode }) {
  return (
    <div className="flex-1 px-gutter pt-7 pb-8 pc:py-6">
      <ul role="list" className="-mx-[12px] pc:-mx-4">
        {children}
      </ul>
    </div>
  );
}

export function Way({ href, children }: { href: string; children: string }) {
  const external = !href.startsWith('/');
  return (
    <li className="group/way relative">
      <span className="absolute inset-x-[12px] top-0 h-px bg-line group-first/way:hidden pc:inset-x-4" />
      <Link
        href={href}
        {...(external && { target: '_blank', rel: 'noopener noreferrer' })}
        className="group/row flex min-h-14 items-center justify-between gap-4 rounded-sm px-[12px] py-2.5 text-lead leading-[1.4] font-heavy tracking-[-0.02em] transition-colors duration-150 hover:bg-panel active:bg-panel-pressed pc:px-4"
      >
        {children}
        <svg
          viewBox="0 0 24 24"
          aria-hidden="true"
          className="size-5 flex-none fill-none stroke-current stroke-[1.75] text-ink-secondary [stroke-linecap:round] [stroke-linejoin:round] group-hover/row:text-brand"
        >
          <path d="m9.5 6 6 6-6 6" />
        </svg>
      </Link>
    </li>
  );
}
