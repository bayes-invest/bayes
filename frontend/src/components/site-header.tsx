import Link from 'next/link';
import { Wordmark } from './wordmark';

const MENU = [{ href: '/', label: '오늘의 공시' }] as const;

export type MenuHref = (typeof MENU)[number]['href'];

export function SiteHeader({ current }: { current?: MenuHref }) {
  return (
    <header className="bg-brand text-on-brand">
      <div className="mx-auto flex max-w-160 items-center justify-between py-2 pr-2 pl-4">
        <Link href="/" className="flex min-h-11 items-center focus-visible:outline-on-brand">
          <Wordmark />
        </Link>
        <nav>
          <ul className="flex">
            {MENU.map(({ href, label }) => (
              <li key={href}>
                <Link
                  href={href}
                  aria-current={href === current ? 'page' : undefined}
                  className="flex min-h-11 items-center px-2 text-sm text-brand-subtle focus-visible:outline-on-brand aria-[current=page]:font-bold aria-[current=page]:text-on-brand aria-[current=page]:underline aria-[current=page]:decoration-2 aria-[current=page]:underline-offset-8"
                >
                  {label}
                </Link>
              </li>
            ))}
          </ul>
        </nav>
      </div>
    </header>
  );
}
