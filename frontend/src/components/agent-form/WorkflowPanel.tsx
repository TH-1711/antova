import { Icon } from '@/components/Icon';
import { Panel } from '@/components/Panel';
import { AGENT_STEPS, LOCKED_STEPS } from '@/lib/agentHub';
import type { AgentDraft } from './useAgentDraft';

const NODE = 'rounded-panel flex min-h-11 w-full max-w-sm items-center justify-center gap-2 border px-4 font-semibold';
const Line = () => <span aria-hidden="true" className="bg-control h-4 w-px" />;

/** Cột giữa: các bước agent làm, từ trên xuống. Bước tắt thì bỏ qua. */
export function WorkflowPanel({ form }: { form: AgentDraft }) {
  const { draft, toggle } = form;
  return (
    <Panel title="Workflow">
      <p className="text-muted mb-3">Bấm một bước để bật hoặc tắt.</p>
      <ol className="grid justify-items-center">
        {AGENT_STEPS.map((step) => {
          const on = draft.steps.includes(step.value);
          return (
            <li key={step.value} className="grid w-full justify-items-center">
              <button
                type="button"
                aria-pressed={on}
                onClick={() => toggle('steps', step.value)}
                className={`${NODE} ${on ? 'border-primary bg-wash text-primary' : 'border-line bg-surface text-muted'}`}
              >
                <Icon name={on ? 'check' : 'x'} />
                {step.label}
                <span className="sr-only">{on ? ', đang bật' : ', đang tắt'}</span>
              </button>
              <Line />
            </li>
          );
        })}
        {LOCKED_STEPS.map((label, i) => (
          <li key={label} className="grid w-full justify-items-center">
            <p className={`${NODE} border-control bg-canvas text-muted border-dashed`}>{`${label} (khóa)`}</p>
            {i < LOCKED_STEPS.length - 1 && <Line />}
          </li>
        ))}
      </ol>
    </Panel>
  );
}
