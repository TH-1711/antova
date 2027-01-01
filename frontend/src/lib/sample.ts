// Nối chuỗi mẫu với API thật. Bộ hồ sơ mẫu là dữ liệu giả trong src/assets/sample.
import hsmt from '@/assets/sample/0-HSMT_IB2500123582.txt?raw';
import coverLetter from '@/assets/sample/1-don_du_thau.txt?raw';
import contract from '@/assets/sample/2-hop_dong_tuong_tu.txt?raw';
import registration from '@/assets/sample/3-dang_ky_doanh_nghiep.txt?raw';
import proposal from '@/assets/sample/4-de_xuat_ky_thuat.txt?raw';
import { aiHubApi } from '@/lib/aiHub';
import { api } from '@/lib/api';
import { bidApi } from '@/lib/bids';
import { factApi, fileApi } from '@/lib/capabilities';
import { dossiersApi } from '@/lib/dossiersApi';
import { toPagedText } from '@/lib/pagedText';
import { runSample, SAMPLE_FILE_NAMES, type SampleData, type SampleDeps, type SampleStep } from '@/lib/sampleRun';
import { guardDeps } from '@/lib/sampleRunStore';
import { getSession } from '@/lib/session';

const DATA: SampleData = {
  hsmt: toPagedText(hsmt),
  files: [coverLetter, contract, registration, proposal].map((content, i) => ({
    name: SAMPLE_FILE_NAMES[i]!,
    content,
  })),
};

const signal = () => new AbortController().signal;

const textFile = (name: string, content: string) => new File([content], name, { type: 'text/plain' });

const deps: SampleDeps = {
  findTenders: async (q) => (await api.tenders({ q, category: '', page: 1 }, signal())).data,
  documentPageCount: async (tenderId) => (await aiHubApi.document(tenderId, signal())).pageCount,
  saveDocument: aiHubApi.saveDocument,
  listFacts: () => factApi.list(signal()),
  listEvidenceFiles: () => fileApi.list(signal()),
  uploadEvidence: (name, content) => {
    const form = new FormData();
    form.append('file', new File([content], name, { type: 'application/pdf' }));
    return fileApi.upload(form);
  },
  createFact: factApi.create,
  confirmFact: factApi.confirm,
  listExtractions: (tenderId) => api.extractions(tenderId, signal()),
  requestExtraction: api.requestExtraction,
  listBids: (tenderId) => bidApi.ofTender(tenderId, signal()),
  createBid: bidApi.create,
  joinBid: (bidId) => bidApi.move(bidId, 'PREPARING'),
  listBidFiles: (bidId) => dossiersApi.files(bidId, signal()),
  uploadBidFile: (bidId, name, content) => dossiersApi.upload(bidId, textFile(name, content)),
};

export function loadSample(user: { id: string; isAdmin: boolean }, onStep: (step: SampleStep) => void) {
  const guarded = guardDeps(deps, () => getSession()?.user.id === user.id);
  return runSample(guarded, DATA, user, onStep);
}
