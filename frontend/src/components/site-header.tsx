import Link from 'next/link';
import { HeaderLine } from './header-line';
import { Wordmark } from './wordmark';

/** pinned면 PC에서 고정하고 휴대폰에서는 아래의 옅은 띠와 이어진다. 값은 내렸을 때 나타나는 선의 너비다 */
type Props = { pinned?: 'half' | 'full' };

export function SiteHeader({ pinned }: Props) {
  return (
    <header
      className={`flex min-h-15 items-center px-gutter text-brand pc:min-h-19 ${pinned ? 'bg-panel pc:bg-page pinned:sticky pinned:top-0 pinned:z-20' : ''}`}
    >
      <Link href="/" className="flex min-h-11 items-center">
        <Wordmark />
      </Link>
      {pinned && (
        <HeaderLine className={pinned === 'half' ? 'right-[calc(50%+72px)]' : 'right-gutter'} />
      )}
    </header>
  );
}
