// M2-21: luật cổng duyệt, khóa và tên file tải về (lib/dossierGates.ts).
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  archiveName, draftState, gateState, latestReady, lockBlockers, openLock, sealDossier, sectionsFor,
} from '../src/lib/dossierGates.ts';
import { approval, approvedDrafts, dossierLock, draft, draftApprovals, KINDS } from './helpers/fixtures.mjs';

const TITLES = ['Đơn dự thầu', 'Năng lực và kinh nghiệm', 'Đề xuất kỹ thuật'];
const SECTIONS = KINDS.map((kind, i) => ({ kind, title: TITLES[i] }));
const PERSONNEL = { kind: 'PERSONNEL', title: 'Nhân sự chủ chốt' };
const RUNNING = 'AI đang soạn một mục. Chờ xong rồi khóa.';
const PLAN_WAITING = 'Cổng 2 chưa được duyệt.';
const PLAN_STALE = 'Cổng 2 đã hết hiệu lực, cần duyệt lại.';

const pending = (over) => draft({ id: 'p', status: 'PENDING', content: null, review: 'WAITING', ...over });
const failed = (over) => draft({ id: 'x', status: 'FAILED', content: null, review: 'WAITING', ...over });
const personnel = (over) => draft({ id: 'd4', kind: 'PERSONNEL', ...over });
/** Cổng 2 và mọi bản nháp đã duyệt, còn hiệu lực. */
const allApproved = (drafts = approvedDrafts()) => [approval(), ...draftApprovals(drafts)];
const blockers = (drafts, approvals) => lockBlockers(drafts, approvals).sort();

test('latestReady: bản DONE mới nhất của đúng mục, bỏ qua bản đang soạn và bản lỗi', () => {
  const drafts = [
    draft({ id: 'tech', kind: 'TECHNICAL' }), pending(), failed(),
    draft({ id: 'new', review: 'REJECTED' }), draft({ id: 'old' }),
  ];
  assert.equal(latestReady(drafts, 'COVER_LETTER').id, 'new');
  assert.equal(latestReady(drafts, 'TECHNICAL').id, 'tech');
  assert.equal(latestReady(drafts, 'CAPABILITY'), undefined);
  assert.equal(latestReady([], 'COVER_LETTER'), undefined);
  assert.equal(latestReady([pending(), failed()], 'COVER_LETTER'), undefined);
});

test('sectionsFor: luôn đủ ba mục bắt buộc, đúng thứ tự và tên', () => {
  assert.deepEqual(sectionsFor([]), SECTIONS);
  assert.deepEqual(sectionsFor(approvedDrafts()), SECTIONS);
});

test('sectionsFor: thêm Nhân sự chủ chốt chỉ khi có bản PERSONNEL đã soạn xong', () => {
  assert.deepEqual(sectionsFor([personnel()]), [...SECTIONS, PERSONNEL]);
  assert.deepEqual(sectionsFor([personnel({ review: 'REJECTED' })]), [...SECTIONS, PERSONNEL]);
  assert.deepEqual(sectionsFor([pending({ kind: 'PERSONNEL' }), failed({ kind: 'PERSONNEL' })]), SECTIONS);
  assert.deepEqual(sectionsFor([failed({ kind: 'PERSONNEL' }), personnel()]), [...SECTIONS, PERSONNEL]);
});

test('gateState: không có lượt của cổng thì WAITING, kể cả khi cổng khác đã duyệt', () => {
  for (const gate of [2, 4]) assert.equal(gateState([], gate), 'WAITING', String(gate));
  assert.equal(gateState([approval({ gate: 4 })], 2), 'WAITING');
  assert.equal(gateState([approval({ gate: 2 }), ...draftApprovals(approvedDrafts())], 4), 'WAITING');
});

test('gateState: có lượt còn hiệu lực thì APPROVED, dù lượt cũ hơn đã hết', () => {
  for (const gate of [2, 4]) {
    const newer = approval({ id: 'new', gate });
    const older = approval({ id: 'old', gate, valid: false });
    assert.equal(gateState([newer, older], gate), 'APPROVED');
    // Không dựa vào thứ tự: chỉ cần có một lượt valid.
    assert.equal(gateState([older, newer], gate), 'APPROVED');
  }
});

test('gateState: mọi lượt của cổng đều hết hiệu lực thì STALE', () => {
  const approvals = [approval({ gate: 4, valid: false }), approval({ id: 'o', gate: 4, valid: false }), approval()];
  assert.equal(gateState(approvals, 4), 'STALE');
  assert.equal(gateState(approvals, 2), 'APPROVED');
});

test('draftState: WAITING và REJECTED theo bản nháp, kể cả khi còn lượt duyệt cũ', () => {
  for (const review of ['WAITING', 'REJECTED']) {
    const one = draft({ review });
    assert.equal(draftState(one, []), review);
    assert.equal(draftState(one, draftApprovals([one])), review);
  }
});

test('draftState: APPROVED cần lượt cổng 3 đúng bản nháp và còn hiệu lực', () => {
  const one = draft();
  const mine = (over) => approval({ gate: 3, draftId: one.id, ...over });
  assert.equal(draftState(one, [mine()]), 'APPROVED');
  assert.equal(draftState(one, [mine({ id: 'old', valid: false }), mine()]), 'APPROVED');
  assert.equal(draftState(one, []), 'STALE');
  assert.equal(draftState(one, [mine({ valid: false })]), 'STALE');
  assert.equal(draftState(one, [mine({ draftId: 'khac' })]), 'STALE');
  assert.equal(draftState(one, [approval({ gate: 2 }), approval({ gate: 4 })]), 'STALE');
});

test('lockBlockers: đủ điều kiện thì rỗng, không cần cổng 4', () => {
  assert.deepEqual(lockBlockers(approvedDrafts(), allApproved()), []);
});

test('lockBlockers: cổng 2 chưa duyệt hoặc đã hết hiệu lực', () => {
  const drafts = approvedDrafts();
  assert.deepEqual(lockBlockers(drafts, draftApprovals(drafts)), [PLAN_WAITING]);
  const stale = [approval({ valid: false }), ...draftApprovals(drafts)];
  assert.deepEqual(lockBlockers(drafts, stale), [PLAN_STALE]);
});

test('lockBlockers: chưa có gì thì một dòng cổng 2 và một dòng mỗi mục bắt buộc', () => {
  const expected = [PLAN_WAITING, ...TITLES.map((t) => `${t}: chưa có bản nháp.`)];
  assert.deepEqual(blockers([], []), expected.sort());
});

test('lockBlockers: mỗi mục nêu đúng lý do', () => {
  const drafts = [
    draft({ id: 'a', review: 'WAITING' }),
    draft({ id: 'b', kind: 'CAPABILITY', review: 'REJECTED' }),
    // Bản cũ đã duyệt không thay cho bản mới nhất bị trả lại.
    draft({ id: 'b0', kind: 'CAPABILITY' }),
    draft({ id: 'c', kind: 'TECHNICAL' }),
  ];
  const approvals = [approval(), ...draftApprovals([draft({ id: 'b0' })])];
  assert.deepEqual(blockers(drafts, approvals), [
    'Đơn dự thầu: bản nháp đang chờ duyệt.',
    'Năng lực và kinh nghiệm: bản nháp cần sửa.',
    'Đề xuất kỹ thuật: lượt duyệt đã hết hiệu lực.',
  ].sort());
});

test('lockBlockers: mục Nhân sự chủ chốt đã soạn thì cũng phải duyệt', () => {
  const base = approvedDrafts();
  const waiting = [...base, personnel({ review: 'WAITING' })];
  assert.deepEqual(lockBlockers(waiting, allApproved()), ['Nhân sự chủ chốt: bản nháp đang chờ duyệt.']);
  const approved = [...base, personnel()];
  assert.deepEqual(lockBlockers(approved, allApproved()), ['Nhân sự chủ chốt: lượt duyệt đã hết hiệu lực.']);
  assert.deepEqual(lockBlockers(approved, allApproved(approved)), []);
});

test('lockBlockers: bản soạn lại bị lỗi không xóa bản đã duyệt', () => {
  const drafts = [failed(), ...approvedDrafts()];
  assert.deepEqual(lockBlockers(drafts, allApproved()), []);
});

test('lockBlockers: đang soạn lại thì chỉ báo chờ, bản DONE cũ vẫn tính là đã duyệt', () => {
  const drafts = [pending(), ...approvedDrafts()];
  assert.deepEqual(lockBlockers(drafts, allApproved()), [RUNNING]);
});

test('lockBlockers: đang soạn lần đầu, kể cả mục Nhân sự', () => {
  const drafts = approvedDrafts();
  const first = [pending(), ...drafts.slice(1)];
  assert.deepEqual(blockers(first, allApproved()), [RUNNING, 'Đơn dự thầu: chưa có bản nháp.'].sort());
  const extra = [pending({ kind: 'PERSONNEL' }), ...drafts];
  assert.deepEqual(lockBlockers(extra, allApproved()), [RUNNING]);
});

test('openLock: lần khóa chưa mở, không có thì undefined', () => {
  const opened = (id, version) => dossierLock({ id, version, unlockedAt: '2027-01-02T00:00:00Z' });
  assert.equal(openLock([]), undefined);
  assert.equal(openLock([opened('l1', 1)]), undefined);
  assert.equal(openLock([dossierLock({ id: 'l2', version: 2 }), opened('l1', 1)]).id, 'l2');
  assert.equal(openLock([opened('l2', 2), opened('l1', 1)]), undefined);
});

/** API giả ghi lại thứ tự gọi. fail là tên hàm sẽ ném lỗi. */
function sealApi(fail) {
  const calls = [];
  const seal = { lock: dossierLock(), warnings: ['Hồ sơ chưa được chấm.'] };
  const error = new Error('Hồ sơ đã đổi sau khi duyệt.');
  const step = async (name, args, result) => {
    calls.push(`${name}:start`);
    assert.deepEqual(args, name === 'approve' ? ['bid-1', 4] : ['bid-1']);
    await new Promise((resolve) => setImmediate(resolve));
    if (fail === name) throw error;
    calls.push(`${name}:done`);
    return result;
  };
  const api = {
    approve: (...args) => step('approve', args, approval({ gate: 4 })),
    lock: (...args) => step('lock', args, seal),
  };
  return { api, calls, seal, error };
}

test('sealDossier: cổng 4 chưa duyệt hoặc hết hiệu lực thì duyệt xong rồi mới khóa', async () => {
  for (const gate4 of ['WAITING', 'STALE']) {
    const { api, calls, seal } = sealApi();
    assert.deepEqual(await sealDossier(api, 'bid-1', gate4), seal);
    assert.deepEqual(calls, ['approve:start', 'approve:done', 'lock:start', 'lock:done'], gate4);
  }
});

test('sealDossier: cổng 4 đã duyệt thì chỉ khóa', async () => {
  const { api, calls, seal } = sealApi();
  assert.deepEqual(await sealDossier(api, 'bid-1', 'APPROVED'), seal);
  assert.deepEqual(calls, ['lock:start', 'lock:done']);
});

test('sealDossier: duyệt lỗi thì không khóa và ném đúng lỗi', async () => {
  const { api, calls, error } = sealApi('approve');
  await assert.rejects(sealDossier(api, 'bid-1', 'WAITING'), (e) => e === error);
  assert.deepEqual(calls, ['approve:start']);
});

test('sealDossier: khóa lỗi thì ném lỗi ra ngoài, kể cả sau khi duyệt được', async () => {
  for (const gate4 of ['WAITING', 'APPROVED']) {
    const { api, error } = sealApi('lock');
    await assert.rejects(sealDossier(api, 'bid-1', gate4), (e) => e === error, gate4);
  }
});

test('archiveName: mã gói và phiên bản', () => {
  assert.equal(archiveName('TBMT-2027-001', 1), 'ho-so-TBMT-2027-001-v1.zip');
  assert.equal(archiveName('Gói số 5 (đợt 2)', 12), 'ho-so-Gói số 5 (đợt 2)-v12.zip');
});

test('archiveName: bỏ ký tự cấm của Windows và ký tự điều khiển', () => {
  assert.equal(archiveName('IB<2027>:"01"/02\\03|04?05*', 2), 'ho-so-IB20270102030405-v2.zip');
  assert.equal(archiveName('a\nb\tc\u0000d\u001f', 3), 'ho-so-abcd-v3.zip');
  for (const code of ['../../etc/passwd', '///', '']) {
    const name = archiveName(code, 1);
    assert.match(name, /^ho-so-.*-v1\.zip$/, JSON.stringify(code));
    assert.doesNotMatch(name, /[\\/<>:"|?*\u0000-\u001f]/, JSON.stringify(code));
  }
});

// Ghép các hàm như màn hình: lượt duyệt do máy chủ trả, kèm valid.
test('HSMT đổi sau khi duyệt: mọi cổng cần duyệt lại và không khóa được', () => {
  const drafts = approvedDrafts();
  const approvals = [...allApproved(drafts), approval({ gate: 4 })].map((a) => ({ ...a, valid: false }));
  assert.deepEqual([gateState(approvals, 2), gateState(approvals, 4)], ['STALE', 'STALE']);
  assert.deepEqual(drafts.map((d) => draftState(d, approvals)), ['STALE', 'STALE', 'STALE']);
  const expected = [PLAN_STALE, ...TITLES.map((t) => `${t}: lượt duyệt đã hết hiệu lực.`)];
  assert.deepEqual(blockers(drafts, approvals), expected.sort());
});

test('đổi file đính kèm: chỉ mất duyệt cổng 4, vẫn khóa được sau khi duyệt lại', () => {
  const drafts = approvedDrafts();
  const approvals = [...allApproved(drafts), approval({ gate: 4, valid: false })];
  assert.equal(gateState(approvals, 4), 'STALE');
  assert.deepEqual(lockBlockers(drafts, approvals), []);
});
