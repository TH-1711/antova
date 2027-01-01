// REL-02: chuỗi bước "Dùng dữ liệu mẫu" (lib/sampleRun.ts) trên công ty mới, và khi bấm lại.
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  runSample, SAMPLE_CODE, SAMPLE_EVIDENCE, SAMPLE_FACT, SAMPLE_FILE_NAMES,
} from '../src/lib/sampleRun.ts';
import { DATA, FILE_NAMES, TENDER, sampleServer } from './helpers/sampleServer.mjs';

const ADMIN = { isAdmin: true };
const STAFF = { isAdmin: false };
const names = (files) => files.map((f) => f.fileName).sort();

test('hằng số đúng với bộ hồ sơ mẫu', () => {
  assert.equal(SAMPLE_CODE, 'IB2500123582');
  assert.deepEqual([...SAMPLE_FILE_NAMES], FILE_NAMES);
  assert.equal(SAMPLE_FACT.field, 'contract.similar_value');
  assert.equal(SAMPLE_FACT.value, 720_000_000);
  assert.equal(SAMPLE_FACT.unit, 'VND');
  assert.equal(SAMPLE_FACT.kind, 'CONTRACT');
  assert.match(SAMPLE_FACT.name, /^\[Mẫu\]/);
  // Kho minh chứng chỉ nhận PDF, JPG, PNG (EvidenceFileType), không nhận .txt.
  assert.match(SAMPLE_EVIDENCE.name, /^\[Mẫu\].*\.pdf$/);
  assert.ok(SAMPLE_EVIDENCE.content.startsWith('%PDF-'));
});

test('công ty mới, ADMIN: đi đủ chuỗi, đúng thứ tự, trả tenderId', async () => {
  const server = sampleServer();
  assert.deepEqual(await runSample(server.deps, DATA, ADMIN), { tenderId: TENDER.id });
  assert.deepEqual(server.writes(), [
    'saveDocument', 'uploadEvidence', 'createFact', 'confirmFact', 'createBid',
    'uploadBidFile', 'uploadBidFile', 'uploadBidFile', 'uploadBidFile',
  ]);
  assert.equal(server.state.document, DATA.hsmt);
  assert.deepEqual(names(server.state.bidFiles), FILE_NAMES);
  for (const file of DATA.files) {
    assert.equal(server.state.bidFiles.find((f) => f.fileName === file.name).content, file.content);
  }
});

test('chỉ số mẫu: có minh chứng, không thiếu giấy, được xác nhận', async () => {
  const server = sampleServer();
  await runSample(server.deps, DATA, ADMIN);
  const [fact] = server.state.facts;
  const [evidence] = server.state.evidence;
  assert.equal(server.state.facts.length, 1);
  assert.equal(evidence.fileName, SAMPLE_EVIDENCE.name);
  assert.equal(evidence.content, SAMPLE_EVIDENCE.content);
  assert.equal(fact.confirmed, true);
  assert.deepEqual(
    [fact.kind, fact.field, fact.value, fact.unit, fact.expiresOn, fact.missingDocs],
    ['CONTRACT', 'contract.similar_value', 720_000_000, 'VND', null, []],
  );
  assert.deepEqual(fact.evidence, [{ fileId: evidence.id, page: 1 }]);
});

test('bấm lần hai: không ghi gì thêm', async () => {
  const server = sampleServer();
  await runSample(server.deps, DATA, ADMIN);
  const before = server.writes().length;
  assert.deepEqual(await runSample(server.deps, DATA, ADMIN), { tenderId: TENDER.id });
  assert.equal(server.writes().length, before);
});

test('đã nạp HSMT thì không ghi đè', async () => {
  const server = sampleServer({ pageCount: 12, document: 'HSMT thật', extractions: [{ status: 'DONE' }] });
  await runSample(server.deps, DATA, ADMIN);
  assert.equal(server.state.document, 'HSMT thật');
  assert.ok(!server.names().includes('saveDocument'));
  assert.ok(!server.names().includes('requestExtraction'));
});

test('trích yêu cầu: chỉ gọi khi chưa có lần DONE hoặc PENDING', async () => {
  const requested = async (statuses) => {
    const server = sampleServer({ pageCount: 3, extractions: statuses.map((status) => ({ status })) });
    await runSample(server.deps, DATA, ADMIN);
    return server.names().filter((m) => m === 'requestExtraction').length;
  };
  assert.equal(await requested([]), 1);
  assert.equal(await requested(['FAILED']), 1);
  assert.equal(await requested(['PENDING']), 0);
  assert.equal(await requested(['DONE']), 0);
  assert.equal(await requested(['FAILED', 'DONE']), 0);
});

test('HSMT vừa nạp được máy chủ tự trích thì không gọi trích lần nữa', async () => {
  const server = sampleServer();
  await runSample(server.deps, DATA, ADMIN);
  assert.ok(!server.names().includes('requestExtraction'));
});

test('STAFF: không đụng /capabilities, các bước còn lại vẫn chạy', async () => {
  const server = sampleServer();
  assert.deepEqual(await runSample(server.deps, DATA, STAFF), { tenderId: TENDER.id });
  assert.deepEqual(server.adminCalls(), []);
  assert.deepEqual(names(server.state.bidFiles), FILE_NAMES);
});

test('công ty đã có chỉ số thì không thêm chỉ số mẫu', async () => {
  const own = { id: 'own', name: 'Hợp đồng thật', field: 'finance.net_worth', value: 5, confirmed: false };
  const server = sampleServer({ facts: [own] });
  await runSample(server.deps, DATA, ADMIN);
  assert.deepEqual(server.adminCalls().filter((m) => m !== 'listFacts' && m !== 'listEvidenceFiles'), []);
  assert.deepEqual(server.state.facts, [own]);
});

test('chỉ số mẫu người dùng đã sửa giá trị thì không tự xác nhận lại', async () => {
  const edited = { ...SAMPLE_FACT, id: 'f', value: 800_000_000, confirmed: false };
  const server = sampleServer({ facts: [edited] });
  await runSample(server.deps, DATA, ADMIN);
  assert.ok(!server.names().includes('confirmFact'));
  assert.ok(!server.names().includes('createFact'));
});

test('nạp dở: chỉ tải file còn thiếu, không ghi đè file trùng tên', async () => {
  const mine = { fileName: '2-hop_dong_tuong_tu.txt', content: 'bản người dùng tự tải' };
  const server = sampleServer({ bids: [{ id: 'b1', dossierLocked: false }], bidFiles: [mine] });
  await runSample(server.deps, DATA, ADMIN);
  assert.ok(!server.names().includes('createBid'));
  assert.equal(server.calls.filter(([m]) => m === 'uploadBidFile').length, 3);
  assert.equal(server.state.bidFiles.find((f) => f.fileName === mine.fileName).content, mine.content);
  assert.deepEqual(names(server.state.bidFiles), FILE_NAMES);
});

test('hồ sơ đã khóa: không tải file, vẫn mở được gói', async () => {
  const server = sampleServer({ bids: [{ id: 'b1', dossierLocked: true }] });
  assert.deepEqual(await runSample(server.deps, DATA, ADMIN), { tenderId: TENDER.id });
  assert.ok(!server.names().includes('uploadBidFile'));
});
