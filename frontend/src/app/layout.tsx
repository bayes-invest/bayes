import type { Metadata } from 'next';
import type { ReactNode } from 'react';
import 'wanted-sans/fonts/webfonts/variable/split/WantedSansVariable.css';
import './globals.css';

export const metadata: Metadata = { title: 'Bayes' };

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="ko">
      <body>{children}</body>
    </html>
  );
}
