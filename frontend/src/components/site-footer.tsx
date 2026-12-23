/** 면책은 API가 준 값만 보인다. 값이 없으면 비운다 (REQ-DIS-15) */
export function SiteFooter({ disclaimer }: { disclaimer?: string }) {
  if (!disclaimer) return null;
  return (
    <footer className="mx-auto max-w-160 px-4 pb-6 text-sm text-ink-secondary">
      <p>{disclaimer}</p>
    </footer>
  );
}
