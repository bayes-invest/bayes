/** 고정된 줄에 가려지지 않은 첫 줄의 순서. 맨 위를 보고 있거나 보이는 줄이 없으면 null (REQ-WEB-30) */
export function firstReadableRow(rowTops: number[], coveredUntil: number): number | null {
  const index = rowTops.findIndex((top) => top >= coveredUntil);
  return index > 0 ? index : null;
}
