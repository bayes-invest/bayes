'use client';

import { type ElementType, useLayoutEffect, useRef } from 'react';

type Props = {
  as: 'h1' | 'dd';
  text: string;
  /** 줄일 수 있는 가장 작은 크기(rem) */
  minRem: number;
  /** 가장 작게 줄여도 넘칠 때 줄을 바꾼다. 아니면 클래스의 말줄임을 따른다 */
  wrap?: boolean;
  className: string;
};

/** 칸보다 긴 회사명과 숫자는 글자를 줄여 한 줄에 맞춘다 (docs/DESIGN.md Typography) */
export function FitText({ as, text, minRem, wrap = false, className }: Props) {
  const Tag: ElementType = as;
  const ref = useRef<HTMLHeadingElement>(null);

  useLayoutEffect(() => {
    const element = ref.current;
    if (!element) return;
    const refit = () => fit(element, minRem, wrap);
    refit();
    document.fonts?.ready.then(refit);
    window.addEventListener('resize', refit);
    // 창 크기는 그대로인데 글자만 키우면 resize가 오지 않는다
    let frame = 0;
    const observer =
      typeof ResizeObserver === 'undefined'
        ? null
        : new ResizeObserver(() => {
            cancelAnimationFrame(frame);
            frame = requestAnimationFrame(refit);
          });
    observer?.observe(element);
    return () => {
      window.removeEventListener('resize', refit);
      observer?.disconnect();
      cancelAnimationFrame(frame);
    };
  }, [text, minRem, wrap]);

  const signed = /^[+−]/.test(text);
  return (
    <Tag ref={ref} className={className}>
      {signed && <span className="relative -top-[0.0875em]">{text[0]}</span>}
      {signed ? text.slice(1) : text}
    </Tag>
  );
}

function fit(element: HTMLElement, minRem: number, wrap: boolean) {
  element.style.fontSize = '';
  element.style.whiteSpace = '';
  const range = document.createRange();
  if (!range.getBoundingClientRect) return;
  range.selectNodeContents(element);

  // 1px보다 작은 넘침도 잘리므로 소수점까지 잰다
  const overflows = () =>
    range.getBoundingClientRect().width > element.getBoundingClientRect().width + 0.01;
  const rem = parseFloat(getComputedStyle(document.documentElement).fontSize);
  const floor = minRem * rem;
  let size = parseFloat(getComputedStyle(element).fontSize);
  while (overflows() && size > floor) {
    size = Math.max(size - 1, floor);
    // px로 두면 글자를 다시 줄여도 칸 크기가 그대로라 알아채지 못한다
    element.style.fontSize = `${size / rem}rem`;
  }
  if (wrap && overflows()) element.style.whiteSpace = 'normal';
}
