const RIGHTS_ISSUE = '회사가 새 주식을 발행하고, 그 값으로 돈을 받는 것이에요.';
const BUYBACK = '회사가 자기 회사의 주식을 사들이는 것이에요.';

const RIGHTS_ISSUE_QUESTION = '유상증자가 뭐예요?';
const BUYBACK_QUESTION = '자기주식 취득이 뭐예요?';
const CB_ISSUE = {
  question: '전환사채가 뭐예요?',
  answer: '나중에 주식으로 바꿀 수 있는 회사채예요.',
};

/** docs/DESIGN.md의 "유형 이름과 도움말" */
const HELP: Record<string, { question: string; answer: string }> = {
  유상증자: { question: RIGHTS_ISSUE_QUESTION, answer: RIGHTS_ISSUE },
  '제3자배정 유상증자': {
    question: RIGHTS_ISSUE_QUESTION,
    answer: `${RIGHTS_ISSUE} 제3자배정은 정해진 투자자에게만 새 주식을 파는 방식이에요.`,
  },
  '주주배정 유상증자': {
    question: RIGHTS_ISSUE_QUESTION,
    answer: `${RIGHTS_ISSUE} 주주배정은 지금 주주에게 새 주식을 먼저 살 수 있게 하는 방식이에요.`,
  },
  '일반공모 유상증자': {
    question: RIGHTS_ISSUE_QUESTION,
    answer: `${RIGHTS_ISSUE} 일반공모는 누구나 새 주식을 신청할 수 있는 방식이에요.`,
  },
  전환사채: CB_ISSUE,
  '사모 전환사채': CB_ISSUE,
  '공모 전환사채': CB_ISSUE,
  '자기주식 취득': { question: BUYBACK_QUESTION, answer: BUYBACK },
  '자기주식 직접 취득': {
    question: BUYBACK_QUESTION,
    answer: `${BUYBACK} 직접 취득은 회사가 바로 사는 방식이에요.`,
  },
  '자기주식 신탁 취득': {
    question: BUYBACK_QUESTION,
    answer: `${BUYBACK} 신탁 취득은 증권사나 은행에 맡겨 사는 방식이에요.`,
  },
  '주식 소각': {
    question: '주식 소각이 뭐예요?',
    answer: '회사가 주식을 없애 전체 주식 수를 줄이는 것이에요.',
  },
  무상증자: {
    question: '무상증자가 뭐예요?',
    answer: '회사가 주주에게 돈을 받지 않고 새 주식을 나눠 주는 것이에요.',
  },
  공급계약: {
    question: '공급계약이 뭐예요?',
    answer: '회사가 물건이나 서비스를 팔기로 맺은 큰 계약이에요.',
  },
  대량보유: {
    question: '대량보유가 뭐예요?',
    answer: '한 회사의 주식을 5% 이상 가진 사람이 얼마나 가졌는지 알리는 보고예요.',
  },
};

export function typeHelpOf(typeName: string) {
  return HELP[typeName];
}
