type Props = { disclaimer?: string; onPanel?: boolean };

/** 면책은 API가 준 값만 보인다. 값이 없으면 비운다 (REQ-DIS-15). onPanel이면 PC에서도 옅은 판을 둔다 */
export function SiteFooter({ disclaimer, onPanel = false }: Props) {
  if (!disclaimer) return null;
  const pc = onPanel ? 'pc:py-4' : 'pc:border-0 pc:bg-transparent pc:pt-0 pc:pb-10';
  return (
    <footer
      className={`border-t border-line bg-panel px-gutter pt-6 pb-12 text-note text-ink-secondary ${pc}`}
    >
      <p>{disclaimer}</p>
    </footer>
  );
}
