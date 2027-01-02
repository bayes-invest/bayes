import { typeHelpOf } from '@/lib/type-help';
import { Help } from './help';

export function TypeHelp({ typeName, onPanel }: { typeName: string; onPanel?: boolean }) {
  const help = typeHelpOf(typeName);
  return (
    help && (
      <Help title={help.question} onPanel={onPanel}>
        {help.answer}
      </Help>
    )
  );
}
