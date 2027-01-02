// @vitest-environment jsdom
import { act, cleanup, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { FitText } from './fit-text';

const BOX = 272;
const CSS_REM = 2.625;
let resized: () => void;
let rem: number;

const sizeOf = (element: HTMLElement) => {
  const inline = element.style.fontSize;
  if (inline.endsWith('px')) return parseFloat(inline);
  return (inline ? parseFloat(inline) : CSS_REM) * rem;
};

/** 글자 너비는 글자 크기의 3.5배, 칸은 272px로 둔다 */
beforeEach(() => {
  rem = 16;
  vi.stubGlobal(
    'ResizeObserver',
    class {
      constructor(callback: () => void) {
        resized = callback;
      }
      observe() {}
      disconnect() {}
    },
  );
  vi.stubGlobal('requestAnimationFrame', (run: () => void) => {
    run();
    return 0;
  });
  vi.spyOn(window, 'getComputedStyle').mockImplementation(
    (element) =>
      ({
        fontSize: `${element === document.documentElement ? rem : sizeOf(element as HTMLElement)}px`,
      }) as CSSStyleDeclaration,
  );
  vi.spyOn(HTMLElement.prototype, 'getBoundingClientRect').mockReturnValue({
    width: BOX,
  } as DOMRect);
  Range.prototype.getBoundingClientRect = function () {
    return { width: 3.5 * sizeOf(this.startContainer as HTMLElement) } as DOMRect;
  };
});

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  Reflect.deleteProperty(Range.prototype, 'getBoundingClientRect');
});

describe('FitText (#117)', () => {
  it('화면을 연 뒤 글자를 키우면 칸에 맞게 줄이고, 되돌리면 원래 크기로 돌아온다', () => {
    render(<FitText as="dd" text="300억 원" minRem={1.125} className="" />);
    const value = screen.getByText('300억 원');
    expect(sizeOf(value)).toBe(42);

    rem = 32;
    act(() => resized());
    expect(sizeOf(value) * 3.5).toBeLessThanOrEqual(BOX);
    expect(sizeOf(value)).toBeGreaterThan(70);

    rem = 16;
    expect(sizeOf(value)).toBeLessThan(42);
    act(() => resized());
    expect(sizeOf(value)).toBe(42);
  });
});
