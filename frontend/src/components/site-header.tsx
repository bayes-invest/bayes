import Link from 'next/link';
import { Wordmark } from './wordmark';

export function SiteHeader() {
  return (
    <header className="flex min-h-15 items-center px-gutter text-brand pc:min-h-19">
      <Link href="/" className="flex min-h-11 items-center">
        <Wordmark />
      </Link>
    </header>
  );
}
