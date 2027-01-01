/** 면책은 API가 준 값만 보인다. 값이 없으면 비운다 (REQ-DIS-15) */
export function SiteFooter({ disclaimer }: { disclaimer?: string }) {
  if (!disclaimer) return null;
  return (
    <footer className="border-t border-line bg-panel px-gutter pt-6 pb-12 text-note font-medium text-ink-secondary pc:py-4">
      <p>{disclaimer}</p>
    </footer>
  );
}
