// Bản giả lập của API duyệt (M2-20), lưu trên trình duyệt này. Có API thật thì chỉ thay file này.
// Chỉ import type, để Node nạp thẳng file này khi test.
import type { Approval, Approvals, GateId } from './approvalRules';

export type KeyValueStore = { getItem(key: string): string | null; setItem(key: string, value: string): void };

const GATES: readonly GateId[] = [2, 4];
const keyOf = (bidId: string) => `antova.approvals.${bidId}`;

function isApproval(value: unknown, gate: GateId): value is Approval {
  const approval = value as Partial<Approval> | null | undefined;
  return (
    approval?.gate === gate &&
    typeof approval.fingerprint === 'string' &&
    typeof approval.approvedAt === 'string' &&
    !Number.isNaN(Date.parse(approval.approvedAt))
  );
}

/** Dữ liệu người dùng sửa được, nên chỉ giữ lượt duyệt đúng hình dạng. */
function parse(raw: string | null): Approvals {
  const saved = JSON.parse(raw ?? 'null') as Record<string, unknown> | null;
  const approvals: Approvals = {};
  for (const gate of GATES) {
    const value = saved?.[gate];
    if (isApproval(value, gate)) approvals[gate] = value;
  }
  return approvals;
}

export function createApprovalsApi(store: () => KeyValueStore) {
  function read(bidId: string): Approvals {
    try {
      return parse(store().getItem(keyOf(bidId)));
    } catch {
      // Kho bị chặn hoặc dữ liệu hỏng thì coi như chưa duyệt, người dùng duyệt lại được.
      return {};
    }
  }

  function write(bidId: string, approvals: Approvals): Approvals {
    try {
      store().setItem(keyOf(bidId), JSON.stringify(approvals));
    } catch (cause) {
      throw new Error('Không lưu được lượt duyệt trên trình duyệt này. Cho phép trang lưu dữ liệu rồi thử lại.', {
        cause,
      });
    }
    return approvals;
  }

  return {
    list: async (bidId: string) => read(bidId),
    /** Duyệt lại cổng 2 là đổi kế hoạch, nên lượt khóa cổng 4 cũ bị bỏ. */
    approve: async (bidId: string, gate: GateId, fingerprint: string) => {
      const approvals = read(bidId);
      if (gate === 2) delete approvals[4];
      return write(bidId, { ...approvals, [gate]: { gate, fingerprint, approvedAt: new Date().toISOString() } });
    },
    revoke: async (bidId: string, gate: GateId) => {
      const approvals = read(bidId);
      delete approvals[gate];
      return write(bidId, approvals);
    },
  };
}

export const approvalsApi = createApprovalsApi(() => window.localStorage);
