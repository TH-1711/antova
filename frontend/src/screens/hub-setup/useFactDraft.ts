import { useState } from 'react';
import type { Capability } from '@/lib/capabilities';
import type { HubFact, HubFacts } from '@/lib/hubSend';

/** Chưa chốt lần nào thì chọn sẵn cả kho. Đã chốt thì theo lần chốt trước. */
export function useFactDraft(facts: HubFacts, capabilities: Capability[]) {
  const [picked, setPicked] = useState(() =>
    capabilities
      .filter((c) => facts.version === 0 || facts.items.some((f) => f.capabilityId === c.id))
      .map((c) => c.id),
  );
  const [manual, setManual] = useState<HubFact[]>(() => facts.items.filter((f) => f.capabilityId === null));

  return {
    picked,
    manual,
    toggle: (id: string) => setPicked((now) => (now.includes(id) ? now.filter((v) => v !== id) : [...now, id])),
    add: (fact: HubFact) => setManual((now) => [...now, fact]),
    remove: (index: number) => setManual((now) => now.filter((_, i) => i !== index)),
    items: () => [
      ...picked.map((capabilityId) => ({ capabilityId })),
      ...manual.map(({ kind, name, detail, amount, expiresOn }) => ({ kind, name, detail, amount, expiresOn })),
    ],
  };
}
