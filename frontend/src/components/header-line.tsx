'use client';

import { useSyncExternalStore } from 'react';

const isScrolled = () => window.scrollY > 0;

function watchScroll(onChange: () => void) {
  window.addEventListener('scroll', onChange, { passive: true });
  return () => window.removeEventListener('scroll', onChange);
}

/**
 * 고정된 로고 줄 아래의 선. 아래로 내렸을 때만 보인다.
 * 스크롤 연동 CSS(animation-timeline)는 내릴 것이 없어질 때 선이 화면에 남아 쓰지 않는다
 */
export function HeaderLine({ className }: { className: string }) {
  const scrolled = useSyncExternalStore(watchScroll, isScrolled, () => false);
  return (
    <span
      aria-hidden="true"
      data-testid="header-line"
      className={`absolute bottom-0 left-gutter hidden h-px bg-line transition-opacity duration-150 pinned:block ${scrolled ? 'opacity-100' : 'opacity-0'} ${className}`}
    />
  );
}
