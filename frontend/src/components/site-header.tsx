import Link from 'next/link';
import { Wordmark } from './wordmark';

export function SiteHeader() {
  return (
    <header className="bg-brand text-on-brand">
      <div className="mx-auto flex max-w-160 px-4 py-1">
        <Link href="/" className="flex min-h-11 items-center focus-visible:outline-on-brand">
          <Wordmark />
        </Link>
      </div>
    </header>
  );
}
