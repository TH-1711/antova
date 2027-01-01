// M2-21: đi hết luồng duyệt cổng 2, 3, 4 rồi tải bộ hồ sơ, ghép đúng các module như màn hình sẽ ghép.
import test from 'node:test';
import assert from 'node:assert/strict';
import { createApprovalsApi } from '../src/lib/approvals.ts';
import {
  canDownload, DRAFT_SECTIONS, gateState, latestReady, lockBlockers, lockState, packageFingerprint, planFingerprint,
} from '../src/lib/approvalRules.ts';
import { packageEntries, packageName } from '../src/lib/packageFiles.ts';
import { zipStore } from '../src/lib/zip.ts';
import { approvedDrafts, bidFile, bytes, draft, memoryStore, text } from './helpers/fixtures.mjs';
import { readZip, unzipWithPython } from './helpers/readZip.mjs';

/** Trạng thái màn hình tính lại sau mỗi lần dữ liệu đổi. */
function stateOf(approvals, { unmet, drafts, files, dossierLocked = false }) {
  const gate2 = gateState(approvals[2], planFingerprint(unmet));
  const blockers = lockBlockers(gate2, drafts);
  const lock = lockState(approvals[4], packageFingerprint(drafts, files), blockers);
  return { gate2, blockers, lock, download: canDownload(lock, dossierLocked) };
}

/** Duyệt cổng 2 rồi khóa cả bộ, trả kho lượt duyệt và dữ liệu lúc khóa. */
async function lockedDossier(unmet = ['r1']) {
  const store = memoryStore();
  const api = createApprovalsApi(() => store);
  const data = { unmet, drafts: approvedDrafts(), files: [bidFile()] };
  await api.approve('bid-1', 2, planFingerprint(unmet));
  const approvals = await api.approve('bid-1', 4, packageFingerprint(data.drafts, data.files));
  return { api, approvals, data };
}

test('duyệt đủ ba cổng thì khóa được và tải được', async () => {
  const store = memoryStore();
  const data = { unmet: ['r1'], drafts: approvedDrafts(), files: [bidFile()] };
  const before = stateOf(await createApprovalsApi(() => store).list('bid-1'), data);
  assert.deepEqual([before.gate2, before.lock, before.download], ['WAITING', 'WAITING', false]);
  const { approvals } = await lockedDossier();
  const after = stateOf(approvals, data);
  assert.deepEqual(after, { gate2: 'APPROVED', blockers: [], lock: 'APPROVED', download: true });
});

test('tải bộ hồ sơ: zip đủ bản nháp đã duyệt, file đính kèm trùng tên và mục lục', (t) => {
  const drafts = approvedDrafts().map((d) => ({ ...d, content: `Nội dung ${d.kind}` }));
  const sections = DRAFT_SECTIONS.map(({ kind, title }) => ({ ...latestReady(drafts, kind), title }));
  const files = [
    { fileName: 'Bảo lãnh.pdf', data: bytes('một') },
    { fileName: 'Bảo lãnh.pdf', data: bytes('hai') },
  ];
  const tender = { code: 'TBMT-01', name: 'Cải tạo đường liên xã' };
  const zip = zipStore(packageEntries({ tender, drafts: sections, files, trial: true }));
  const contents = new Map(readZip(zip).map((e) => [e.name, text(e.data)]));
  assert.deepEqual([...contents.keys()].sort(), [
    'ban-nhap/1-Đơn dự thầu.txt', 'ban-nhap/2-Năng lực và kinh nghiệm.txt', 'ban-nhap/3-Đề xuất kỹ thuật.txt',
    'muc-luc.txt', 'tep-dinh-kem/Bảo lãnh (2).pdf', 'tep-dinh-kem/Bảo lãnh.pdf',
  ].sort());
  assert.match(contents.get('ban-nhap/3-Đề xuất kỹ thuật.txt'), /Nội dung TECHNICAL/);
  assert.equal(contents.get('tep-dinh-kem/Bảo lãnh (2).pdf'), 'hai');
  assert.equal(packageName(tender.code), 'ho-so-TBMT-01.zip');
  const unzipped = unzipWithPython(zip);
  if (!unzipped) return t.diagnostic('máy không có Python, bỏ bước giải nén ngoài');
  assert.deepEqual(unzipped.map((e) => e.name).sort(), [...contents.keys()].sort());
});

test('soạn lại sau khi khóa: hết hiệu lực, không tải được, duyệt bản mới vẫn phải khóa lại', async () => {
  const { approvals, data } = await lockedDossier();
  const rewritten = draft({ id: 'd9', review: 'WAITING' });
  const waiting = stateOf(approvals, { ...data, drafts: [rewritten, ...data.drafts] });
  assert.deepEqual([waiting.lock, waiting.download], ['STALE', false]);
  const approved = stateOf(approvals, { ...data, drafts: [{ ...rewritten, review: 'APPROVED' }, ...data.drafts] });
  assert.deepEqual([approved.blockers, approved.lock, approved.download], [[], 'STALE', false]);
});

test('thêm, thay, xóa file hoặc đổi duyệt sau khi khóa: hết hiệu lực', async () => {
  const { approvals, data } = await lockedDossier();
  const variants = {
    thêm: { files: [...data.files, bidFile({ id: 'f2' })] },
    thay: { files: [bidFile({ id: 'f2', uploadedAt: '2027-01-02T00:00:00Z' })] },
    xóa: { files: [] },
    'trả lại': { drafts: data.drafts.map((d, i) => (i === 0 ? { ...d, review: 'REJECTED' } : d)) },
  };
  for (const [label, change] of Object.entries(variants)) {
    const state = stateOf(approvals, { ...data, ...change });
    assert.deepEqual([state.lock, state.download], ['STALE', false], label);
  }
});

test('yêu cầu chưa đạt đổi: cổng 2 hết hiệu lực kéo theo cổng 4', async () => {
  const { approvals, data } = await lockedDossier(['r1', 'r2']);
  assert.equal(stateOf(approvals, { ...data, unmet: ['r2', 'r1'] }).lock, 'APPROVED');
  const state = stateOf(approvals, { ...data, unmet: ['r1'] });
  assert.deepEqual([state.gate2, state.lock, state.download], ['STALE', 'STALE', false]);
});

test('duyệt khi chưa chấm, sau đó có kết quả chấm thì phải duyệt lại', async () => {
  const { approvals, data } = await lockedDossier(null);
  assert.equal(stateOf(approvals, data).gate2, 'APPROVED');
  assert.equal(stateOf(approvals, { ...data, unmet: [] }).gate2, 'STALE');
});

test('lần soạn mới nhất đang chạy hoặc lỗi không phá lượt khóa', async () => {
  const { approvals, data } = await lockedDossier();
  for (const status of ['PENDING', 'FAILED']) {
    const newer = draft({ id: status, status, content: null, review: 'WAITING' });
    assert.equal(stateOf(approvals, { ...data, drafts: [newer, ...data.drafts] }).lock, 'APPROVED', status);
  }
});

test('mở khóa thì không tải được nữa, cổng 2 vẫn còn', async () => {
  const { api, data } = await lockedDossier();
  const state = stateOf(await api.revoke('bid-1', 4), data);
  assert.deepEqual([state.gate2, state.lock, state.download], ['APPROVED', 'WAITING', false]);
});

test('hồ sơ đã nộp: không có lượt duyệt nào trên trình duyệt vẫn tải được', () => {
  const state = stateOf({}, { unmet: null, drafts: [], files: [], dossierLocked: true });
  assert.deepEqual([state.lock, state.download], ['WAITING', true]);
});
