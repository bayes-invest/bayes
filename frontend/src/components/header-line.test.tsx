// @vitest-environment jsdom
import { act, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { HeaderLine } from './header-line';

function scrollTo(y: number) {
  act(() => {
    window.scrollY = y;
    window.dispatchEvent(new Event('scroll'));
  });
}

afterEach(() => {
  window.scrollY = 0;
});

describe('REQ-WEB-36 유형을 골라 목록이 짧아져도 선이 남지 않음', () => {
  it('내렸을 때만 보이고 맨 위로 돌아오면 사라진다', () => {
    render(<HeaderLine className="" />);
    const line = screen.getByTestId('header-line');
    expect(line).toHaveClass('opacity-0');

    scrollTo(1);
    expect(line).toHaveClass('opacity-100');

    scrollTo(0);
    expect(line).toHaveClass('opacity-0');
  });
});
