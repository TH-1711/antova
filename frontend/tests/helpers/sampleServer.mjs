// REL-02: máy chủ giả trong bộ nhớ, đúng các phụ thuộc mà lib/sampleRun.ts nhận (SampleDeps).
// Bắt chước backend ở chỗ quan trọng: lưu HSMT thì tự trích; xác nhận chỉ số cần có minh chứng.

export const TENDER = { id: 't-sample', code: 'IB2500123582' };

export const FILE_NAMES = [
  '1-don_du_thau.txt',
  '2-hop_dong_tuong_tu.txt',
  '3-dang_ky_doanh_nghiep.txt',
  '4-de_xuat_ky_thuat.txt',
];

export const DATA = {
  hsmt: 'Bìa\f\fTrang ba của HSMT mẫu',
  files: FILE_NAMES.map((name) => ({ name, content: `Nội dung giả của ${name}` })),
};

const ADMIN_ONLY = ['listFacts', 'listEvidenceFiles', 'uploadEvidence', 'createFact', 'confirmFact'];
const WRITES = [
  'saveDocument', 'uploadEvidence', 'createFact', 'confirmFact', 'requestExtraction', 'createBid', 'uploadBidFile',
];

const emptyState = () => ({
  tenders: [TENDER],
  pageCount: 0,
  document: null,
  facts: [],
  evidence: [],
  extractions: [],
  bids: [],
  bidFiles: [],
});

/** Các lời gọi của backend thật, chỉ giữ đúng phần mà chuỗi mẫu nhìn thấy. */
function handlers(state, nextId) {
  return {
    findTenders: () => state.tenders.map((t) => ({ ...t })),
    documentPageCount: () => state.pageCount,
    saveDocument: (_tenderId, content) => {
      state.document = content;
      state.pageCount = content.split('\f').filter((page) => page.trim()).length;
      if (state.extractions[0]?.status !== 'FAILED') state.extractions.unshift({ status: 'PENDING' });
    },
    listFacts: () => state.facts.map((f) => ({ ...f })),
    listEvidenceFiles: () => state.evidence.map((f) => ({ ...f })),
    uploadEvidence: (name, content) => {
      const file = { id: nextId('ev'), fileName: name, content };
      state.evidence.unshift(file);
      return { ...file };
    },
    createFact: (input) => {
      const fact = { ...input, id: nextId('fact'), confirmed: false };
      state.facts.push(fact);
      return { ...fact };
    },
    confirmFact: (id) => {
      const fact = state.facts.find((f) => f.id === id);
      if (!fact) throw new Error('Không tìm thấy chỉ số.');
      if (!fact.evidence?.length) throw new Error('Gắn ít nhất một minh chứng rồi mới xác nhận được.');
      fact.confirmed = true;
    },
    listExtractions: () => state.extractions.map((e) => ({ ...e })),
    requestExtraction: () => void state.extractions.unshift({ status: 'PENDING' }),
    listBids: () => state.bids.map((b) => ({ ...b })),
    createBid: () => {
      if (state.bids.length > 0) throw new Error('Gói này đã có trong Quản lý dự thầu.');
      const bid = { id: nextId('bid'), dossierLocked: false };
      state.bids.push(bid);
      return { ...bid };
    },
    listBidFiles: () => state.bidFiles.map((f) => ({ ...f })),
    uploadBidFile: (_bidId, fileName, content) => {
      const rest = state.bidFiles.filter((f) => f.fileName !== fileName);
      state.bidFiles = [...rest, { fileName, content }];
    },
  };
}

/** failOnce(method, message, skip): lần gọi thứ skip+1 tới method ném lỗi, các lần sau chạy bình thường. */
export function sampleServer(initial = {}) {
  const state = { ...emptyState(), ...initial };
  const calls = [];
  const failures = new Map();
  let serial = 0;
  const real = handlers(state, (prefix) => `${prefix}-${++serial}`);
  const deps = Object.fromEntries(
    Object.entries(real).map(([method, handle]) => [
      method,
      async (...args) => {
        calls.push([method, ...args]);
        const failure = failures.get(method);
        if (failure && failure.skip-- === 0) {
          failures.delete(method);
          throw new Error(failure.message);
        }
        return handle(...args);
      },
    ]),
  );
  return {
    state,
    calls,
    deps,
    failOnce: (method, message = `${method} lỗi`, skip = 0) => void failures.set(method, { message, skip }),
    names: () => calls.map(([method]) => method),
    writes: () => calls.map(([method]) => method).filter((m) => WRITES.includes(m)),
    adminCalls: () => calls.map(([method]) => method).filter((m) => ADMIN_ONLY.includes(m)),
  };
}
