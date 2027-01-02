/** 부호는 글꼴에서 숫자보다 낮아 올려 맞춘다 (docs/DESIGN.md 부호) */
export function SignedText({ text }: { text: string }) {
  if (!/^[+−]/.test(text)) return text;
  return (
    <>
      <span className="relative -top-[0.0875em]">{text[0]}</span>
      {text.slice(1)}
    </>
  );
}
