export function StatBasis({ periodText }: { periodText: string }) {
  return (
    <p className="mt-2 text-label font-medium text-pretty text-ink-secondary">
      {`${periodText} 공시를 모았어요. 공시 전 마지막 종가와 비교했어요.`}
    </p>
  );
}
