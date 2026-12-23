// @vitest-environment jsdom
import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import HomePage from './page';

describe('REQ-WEB-29 빈 페이지', () => {
  it('서비스 이름을 제목으로 보인다', () => {
    render(<HomePage />);
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Bayes');
  });
});
