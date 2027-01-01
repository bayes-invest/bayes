// @vitest-environment jsdom
import { render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { LoadFailure } from './load-failure';

vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh: vi.fn() }) }));

describe('REQ-WEB-30 목록 불러오기 실패', () => {
  it('안내는 제목으로, 설명은 본문으로 나눠 보인다', () => {
    render(<LoadFailure />);

    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent(
      /^공시 목록을 불러오지 못했어요$/,
    );
    expect(screen.getByText('잠시 뒤 다시 확인해 주세요')).toBeInTheDocument();
  });
});
