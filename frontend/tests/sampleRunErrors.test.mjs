// REL-02: lỗi giữa chừng phải nói đúng bước, và bấm lại thì làm tiếp, không nhân đôi dữ liệu.
import test from 'node:test';
import assert from 'node:assert/strict';
import { runSample, SampleError } from '../src/lib/sampleRun.ts';
import { DATA, FILE_NAMES, TENDER, sampleServer } from './helpers/sampleServer.mjs';

const ADMIN = { isAdmin: true };

const failure = (step, message) => (error) => {
  assert.ok(error instanceof SampleError, `phải là SampleError, nhận ${error?.constructor?.name}`);
  assert.equal(error.step, step);
  if (message) assert.ok(error.message.includes(message), error.message);
  return true;
};

test('thiếu gói mẫu: báo rõ mã gói, không ghi gì', async () => {
  const server = sampleServer({ tenders: [] });
  await assert.rejects(runSample(server.deps, DATA, ADMIN), failure('tender', 'IB2500123582'));
  assert.deepEqual(server.writes(), []);
});

test('tìm ra gói khác mã thì không dùng nhầm', async () => {
  const other = { id: 'x', code: 'IB25001235820' };
  await assert.rejects(runSample(sampleServer({ tenders: [other] }).deps, DATA, ADMIN), failure('tender'));
  const server = sampleServer({ tenders: [other, TENDER] });
  assert.deepEqual(await runSample(server.deps, DATA, ADMIN), { tenderId: TENDER.id });
});

const STEPS = [
  ['findTenders', 'tender'],
  ['documentPageCount', 'document'],
  ['saveDocument', 'document'],
  ['listFacts', 'capability'],
  ['uploadEvidence', 'capability'],
  ['createFact', 'capability'],
  ['confirmFact', 'capability'],
  ['listExtractions', 'extraction'],
  ['listBids', 'bid'],
  ['createBid', 'bid'],
  ['listBidFiles', 'files'],
  ['uploadBidFile', 'files'],
];

for (const [method, step] of STEPS) {
  test(`lỗi ở ${method}: báo bước "${step}", bấm lại thì xong và không nhân đôi`, async () => {
    const server = sampleServer();
    server.failOnce(method, 'Máy chủ chưa phản hồi được.');
    await assert.rejects(runSample(server.deps, DATA, ADMIN), failure(step, 'Máy chủ chưa phản hồi được.'));
    assert.equal(server.names().at(-1), method, 'không chạy tiếp sau bước lỗi');

    assert.deepEqual(await runSample(server.deps, DATA, ADMIN), { tenderId: TENDER.id });
    assert.equal(server.state.facts.length, 1);
    assert.equal(server.state.facts[0].confirmed, true);
    assert.equal(server.state.evidence.length, 1);
    assert.equal(server.state.bids.length, 1);
    assert.deepEqual(server.state.bidFiles.map((f) => f.fileName).sort(), FILE_NAMES);
  });
}

test('lỗi khi xin trích lại: báo bước "extraction"', async () => {
  const server = sampleServer({ pageCount: 3, extractions: [{ status: 'FAILED' }] });
  server.failOnce('requestExtraction', 'AI đang gặp lỗi.');
  await assert.rejects(runSample(server.deps, DATA, ADMIN), failure('extraction', 'AI đang gặp lỗi.'));
  assert.ok(!server.names().includes('createBid'));
});

test('đứt giữa chừng khi tải file: lần sau chỉ tải phần còn lại', async () => {
  const server = sampleServer();
  server.failOnce('uploadBidFile', 'Không kết nối được máy chủ.', 2);
  await assert.rejects(runSample(server.deps, DATA, ADMIN), failure('files'));
  assert.equal(server.state.bidFiles.length, 2);
  const before = server.calls.filter(([m]) => m === 'uploadBidFile').length;
  await runSample(server.deps, DATA, ADMIN);
  assert.equal(server.calls.filter(([m]) => m === 'uploadBidFile').length - before, 2);
  assert.equal(server.state.bidFiles.length, 4);
});
