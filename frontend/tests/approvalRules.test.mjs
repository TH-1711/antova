// M2-21: luật cổng duyệt (lib/approvalRules.ts).
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  canDownload, DRAFT_SECTIONS, gateState, latestReady, lockBlockers, lockState, packageFingerprint, planFingerprint,
} from '../src/lib/approvalRules.ts';
import { approvedDrafts, bidFile, draft } from './helpers/fixtures.mjs';

const TITLES = ['Đơn dự thầu', 'Năng lực và kinh nghiệm', 'Đề xuất kỹ thuật'];
const approval = (fingerprint, gate = 4) => ({ gate, fingerprint, approvedAt: '2027-01-01T10:00:00Z' });

test('DRAFT_SECTIONS: đủ ba mục, đúng thứ tự và tên', () => {
  assert.deepEqual(DRAFT_SECTIONS.map((s) => [s.kind, s.title]), [
    ['COVER_LETTER', TITLES[0]], ['CAPABILITY', TITLES[1]], ['TECHNICAL', TITLES[2]],
  ]);
});

test('latestReady: lấy bản DONE mới nhất của đúng mục', () => {
  const drafts = [
    draft({ id: 'other', kind: 'TECHNICAL' }),
    draft({ id: 'pending', status: 'PENDING', content: null }),
    draft({ id: 'failed', status: 'FAILED', content: null }),
    draft({ id: 'new', review: 'REJECTED' }),
    draft({ id: 'old' }),
  ];
  // Bản mới nhất bị trả lại vẫn là bản hiện hành, không lùi về bản cũ đã duyệt.
  assert.equal(latestReady(drafts, 'COVER_LETTER').id, 'new');
  assert.equal(latestReady(drafts, 'TECHNICAL').id, 'other');
});

test('latestReady: không có bản DONE thì undefined', () => {
  assert.equal(latestReady([], 'COVER_LETTER'), undefined);
  assert.equal(latestReady([draft({ status: 'PENDING' }), draft({ status: 'FAILED' })], 'COVER_LETTER'), undefined);
  assert.equal(latestReady([draft()], 'CAPABILITY'), undefined);
});

test('gateState: chờ, đã duyệt, hết hiệu lực', () => {
  assert.equal(gateState(undefined, 'x'), 'WAITING');
  assert.equal(gateState(approval('x', 2), 'x'), 'APPROVED');
  assert.equal(gateState(approval('x', 2), 'y'), 'STALE');
  assert.equal(gateState(approval('', 2), 'y'), 'STALE');
});

test('planFingerprint: không phụ thuộc thứ tự, không sửa mảng truyền vào', () => {
  const ids = ['r3', 'r1', 'r2'];
  assert.equal(planFingerprint(ids), planFingerprint(['r1', 'r2', 'r3']));
  assert.deepEqual(ids, ['r3', 'r1', 'r2']);
});

test('planFingerprint: đổi danh sách thì đổi, chưa chấm khác chấm đạt hết', () => {
  const prints = [null, [], ['r1'], ['r2'], ['r1', 'r2']].map(planFingerprint);
  assert.equal(new Set(prints).size, prints.length);
  for (const print of prints) assert.equal(typeof print, 'string');
});

test('packageFingerprint: ổn định, không phụ thuộc thứ tự file, không sửa đầu vào', () => {
  const files = [bidFile({ id: 'f2' }), bidFile({ id: 'f1' })];
  const drafts = approvedDrafts();
  const print = packageFingerprint(drafts, files);
  assert.equal(packageFingerprint(approvedDrafts(), [...files].reverse()), print);
  assert.deepEqual(files.map((f) => f.id), ['f2', 'f1']);
  assert.equal(typeof packageFingerprint([], []), 'string');
});

test('packageFingerprint: đổi khi bản hiện hành của một mục đổi', () => {
  const base = packageFingerprint(approvedDrafts(), []);
  const changed = (drafts) => assert.notEqual(packageFingerprint(drafts, []), base);
  changed([draft({ id: 'd9', review: 'APPROVED' }), ...approvedDrafts()]);
  changed(approvedDrafts().map((d) => (d.id === 'd2' ? { ...d, review: 'REJECTED' } : d)));
  changed(approvedDrafts().map((d) => (d.id === 'd3' ? { ...d, review: 'WAITING' } : d)));
  changed(approvedDrafts().slice(0, 2));
});

test('packageFingerprint: bản đang soạn, bản lỗi, bản cũ không làm đổi', () => {
  const base = packageFingerprint(approvedDrafts(), []);
  const newer = ['PENDING', 'FAILED'].map((status) => draft({ id: status, status, content: null, review: 'WAITING' }));
  assert.equal(packageFingerprint([...newer, ...approvedDrafts()], []), base);
  assert.equal(packageFingerprint([...approvedDrafts(), draft({ id: 'older', review: 'REJECTED' })], []), base);
});

test('packageFingerprint: đổi khi thêm, thay, xóa file', () => {
  const drafts = approvedDrafts();
  const base = packageFingerprint(drafts, [bidFile()]);
  const changed = (files) => assert.notEqual(packageFingerprint(drafts, files), base);
  changed([]);
  changed([bidFile(), bidFile({ id: 'f2' })]);
  changed([bidFile({ id: 'f9' })]);
  changed([bidFile({ sizeBytes: 1201 })]);
  changed([bidFile({ uploadedAt: '2027-01-02T09:00:00Z' })]);
});

test('lockBlockers: đủ điều kiện thì rỗng', () => {
  assert.deepEqual(lockBlockers('APPROVED', approvedDrafts()), []);
});

test('lockBlockers: chưa có bản nháp nào thì mỗi mục một dòng có tên mục', () => {
  const reasons = lockBlockers('APPROVED', []);
  assert.equal(reasons.length, 3);
  for (const title of TITLES) assert.equal(reasons.filter((r) => r.includes(title)).length, 1, title);
});

test('lockBlockers: chờ duyệt, bị trả lại, chỉ có bản lỗi đều chặn', () => {
  const drafts = [
    draft({ id: 'a', review: 'WAITING' }),
    draft({ id: 'b', kind: 'CAPABILITY', review: 'REJECTED' }),
    draft({ id: 'b0', kind: 'CAPABILITY' }),
    draft({ id: 'c', kind: 'TECHNICAL', status: 'FAILED', content: null }),
  ];
  const reasons = lockBlockers('APPROVED', drafts);
  assert.equal(reasons.length, 3);
  for (const title of TITLES) assert.ok(reasons.some((r) => r.includes(title)), title);
});

test('lockBlockers: lần soạn lại bị lỗi không xóa bản đã duyệt', () => {
  const drafts = [draft({ id: 'x', status: 'FAILED', content: null, review: 'WAITING' }), ...approvedDrafts()];
  assert.deepEqual(lockBlockers('APPROVED', drafts), []);
});

test('lockBlockers: cổng 2 chờ hoặc hết hiệu lực thì có lý do tiếng Việt', () => {
  for (const gate2 of ['WAITING', 'STALE']) {
    const reasons = lockBlockers(gate2, approvedDrafts());
    assert.equal(reasons.length, 1, gate2);
    assert.match(reasons[0], /[À-ỹ]/);
  }
  assert.equal(lockBlockers('WAITING', []).length, 4);
});

test('lockState: chờ, đã khóa, hết hiệu lực', () => {
  assert.equal(lockState(undefined, 'x', []), 'WAITING');
  assert.equal(lockState(undefined, 'x', ['thiếu']), 'WAITING');
  assert.equal(lockState(approval('x'), 'x', []), 'APPROVED');
  assert.equal(lockState(approval('x'), 'y', []), 'STALE');
  assert.equal(lockState(approval('x'), 'x', ['thiếu']), 'STALE');
});

test('canDownload: khóa còn hiệu lực hoặc hồ sơ đã nộp', () => {
  assert.equal(canDownload('APPROVED', false), true);
  assert.equal(canDownload('WAITING', false), false);
  assert.equal(canDownload('STALE', false), false);
  for (const lock of ['WAITING', 'APPROVED', 'STALE']) assert.equal(canDownload(lock, true), true, lock);
});
