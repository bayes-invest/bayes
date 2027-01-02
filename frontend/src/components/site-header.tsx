import Link from 'next/link';
import { HeaderLine } from './header-line';
import { Wordmark } from './wordmark';

const MENU = {
  disclosures: { name: '오늘의 공시', href: '/' },
  stats: { name: '통계', href: '/stats' },
};

/** pinned면 PC에서 고정하고 휴대폰에서는 아래의 옅은 띠와 이어진다. 값은 내렸을 때 나타나는 선의 너비다. menu는 지금 있는 메뉴다 */
type Props = { pinned?: 'half' | 'full'; menu?: keyof typeof MENU };

export function SiteHeader({ pinned, menu = 'disclosures' }: Props) {
  return (
    <header
      className={`flex min-h-15 flex-wrap items-center justify-between px-gutter text-brand pc:min-h-19 ${pinned ? 'bg-panel pc:bg-page pinned:sticky pinned:top-0 pinned:z-20' : ''}`}
    >
      <Link href="/" className="flex min-h-11 items-center">
        <Wordmark />
      </Link>
      <nav
        aria-label="메뉴"
        className="flex gap-4 text-label text-ink-secondary narrow:gap-2.5 pc:gap-8"
      >
        {Object.entries(MENU).map(([key, { name, href }]) => (
          <Link
            key={key}
            href={href}
            aria-current={key === menu || undefined}
            className="inline-flex min-h-11 min-w-11 items-center justify-center font-medium transition-colors duration-150 hover:text-brand active:text-ink active:duration-0 aria-[current=true]:font-heavy aria-[current=true]:text-ink"
          >
            {name}
          </Link>
        ))}
      </nav>
      {pinned && (
        <HeaderLine className={pinned === 'half' ? 'right-[calc(50%+72px)]' : 'right-gutter'} />
      )}
    </header>
  );
}
