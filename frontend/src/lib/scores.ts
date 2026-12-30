// Chấm hồ sơ: ghép yêu cầu đã xác nhận với kết quả của API chấm, và lập danh sách việc cần làm.
// Chỉ import type, để Node nạp thẳng file này khi test.
import type { Requirement } from './api';
import type { CheckResult, CheckRow, CheckStatus, Conclusion } from './dossiers';

export type Severity = 'gay_loai' | 'sua_duoc' | 'bo_sung_sau' | 'can_doc_lai';
export type ScoreResult = {
  requirement_id: string;
  status: CheckStatus;
  severity: Severity | null;
  reason: string;
  page: number;
  missing_docs: string[];
};
export type Score = {
  dossier_id: string;
  results: ScoreResult[];
  conclusion: Exclude<Conclusion, 'cho_xac_nhan'>;
};
export type Extract = {
  dossier_id: string;
  requirements: { id: string; label: string; condition: string; quote: string; page: number; confirmed: true }[];
  facts: unknown[];
};
export type TodoItem = { requirement: Requirement; result: CheckResult; label: string; fatal: boolean };

/** Đầu vào của API chấm. Chỉ gửi yêu cầu đã xác nhận, facts còn rỗng vì chưa đọc file. */
export function buildExtract(tenderId: string, requirements: Requirement[]): Extract {
  return {
    dossier_id: tenderId,
    requirements: requirements
      .filter((r) => r.confirmed)
      .map(({ id, name, condition, quote, page }) => ({
        id,
        label: name,
        condition,
        quote,
        page,
        confirmed: true,
      })),
    facts: [],
  };
}

const unscored = ({ id, page }: Requirement): ScoreResult => ({
  requirement_id: id,
  status: 'chua_ro',
  reason: 'Bộ chấm chưa trả kết quả cho yêu cầu này',
  severity: null,
  page,
  missing_docs: [],
});

export function rowsFromScore(requirements: Requirement[], score: Score): CheckRow[] {
  const byId = new Map(score.results.map((r) => [r.requirement_id, r]));
  return requirements.map((requirement) => ({
    requirement,
    result: requirement.confirmed
      ? { ...(byId.get(requirement.id) ?? unscored(requirement)), company_value: null }
      : null,
  }));
}

/** Mức gây loại theo bộ chấm, bộ chấm không nói mới theo yêu cầu. */
const isFatal = (requirement: Requirement, result: CheckResult | null) =>
  result?.severity ? result.severity === 'gay_loai' : requirement.severity === 'Gây loại';

const fatalFailed = ({ requirement, result }: CheckRow) =>
  result !== null && result.status !== 'dat' && isFatal(requirement, result);

/** Kết luận của API, nhưng không bao giờ lạc quan hơn những gì đang hiện trên bảng. */
export function guardConclusion(rows: CheckRow[], fromApi: Score['conclusion']): Conclusion {
  if (fromApi === 'chua_nop_duoc' || rows.some(fatalFailed)) return 'chua_nop_duoc';
  if (rows.some((row) => row.result === null)) return 'cho_xac_nhan';
  if (fromApi === 'san_sang_duyet' && rows.some((row) => row.result?.status !== 'dat')) return 'can_bo_sung';
  return fromApi;
}

const FATAL_LABEL = 'Gây loại, sửa trước đóng thầu';
const LABELS: Record<Severity, string> = {
  gay_loai: FATAL_LABEL,
  sua_duoc: 'Sửa được',
  bo_sung_sau: 'Bổ sung được khi đánh giá',
  can_doc_lai: 'Cần đọc lại',
};
const SHORT_LABELS: Record<Severity, string> = { ...LABELS, gay_loai: 'Gây loại' };
const RANKS: Record<Severity, number> = { gay_loai: 0, sua_duoc: 1, bo_sung_sau: 2, can_doc_lai: 3 };

/** Nhãn ngắn cho cột Hậu quả, cùng mức với danh sách việc cần làm. */
export function consequenceOf({ requirement, result }: CheckRow) {
  const severity = result?.severity;
  const label = severity ? SHORT_LABELS[severity] : requirement.severity;
  return { label, fatal: isFatal(requirement, result) };
}

/** Bộ chấm có mức độ thì theo bộ chấm, không thì theo mức độ của yêu cầu. */
function toTodo(requirement: Requirement, result: CheckResult) {
  const { severity } = result;
  const fatal = isFatal(requirement, result);
  if (severity) {
    const item = { requirement, result, label: LABELS[severity], fatal };
    return { item, rank: RANKS[severity] };
  }
  const item = { requirement, result, label: fatal ? FATAL_LABEL : requirement.severity, fatal };
  return { item, rank: fatal ? 0 : 4 };
}

/** Các dòng chưa đạt, việc gây loại đứng trước. */
export function todoItems(rows: readonly CheckRow[]): TodoItem[] {
  return rows
    .flatMap(({ requirement, result }) =>
      result && result.status !== 'dat' ? [toTodo(requirement, result)] : [],
    )
    .sort((a, b) => a.rank - b.rank)
    .map(({ item }) => item);
}

const CONCLUSIONS: readonly unknown[] = ['chua_nop_duoc', 'can_bo_sung', 'san_sang_duyet'];

/** Đọc câu trả lời của bộ chấm, có bọc {data} hay không đều nhận. Sai mẫu thì ném lỗi để màn hình báo. */
export function readScore(body: unknown): Score {
  const score = (body as { data?: unknown } | null | undefined)?.data ?? body;
  const { results, conclusion } = (score ?? {}) as Partial<Score>;
  if (!Array.isArray(results) || !CONCLUSIONS.includes(conclusion)) {
    throw new Error('Bộ chấm trả dữ liệu không đúng mẫu.');
  }
  return score as Score;
}

/** null khi máy chủ chưa có API chấm. Lỗi khác vẫn ném ra cho màn hình báo. */
export async function scoreOrNull(
  extract: Extract,
  post: (extract: Extract) => Promise<Score>,
): Promise<Score | null> {
  try {
    return await post(extract);
  } catch (e) {
    if ((e as { code?: unknown } | null)?.code === 'not_found') return null;
    throw e;
  }
}
