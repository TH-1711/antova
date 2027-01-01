// REL-02, lượt phản biện: công ty đang dùng thật và chỉ số mẫu đã bị gỡ minh chứng.
import test from 'node:test';
import assert from 'node:assert/strict';
import { runSample, SAMPLE_FACT, shouldShowGuide } from '../src/lib/sampleRun.ts';
import { guardDeps, runState, startRun } from '../src/lib/sampleRunStore.ts';
import { DATA, FILE_NAMES, sampleServer } from './helpers/sampleServer.mjs';

const ADMIN = { isAdmin: true };

test('chỉ số mẫu đã bị gỡ minh chứng: không xác nhận lại, không tạo thêm', async () => {
  const stripped = { ...SAMPLE_FACT, id: 'f', confirmed: false, evidence: [] };
  const server = sampleServer({ facts: [stripped] });
  await runSample(server.deps, DATA, ADMIN);
  assert.deepEqual(server.adminCalls(), ['listFacts']);
});

test('công ty đã có HSMT, chỉ số, lần trích và hồ sơ đủ file: không ghi gì', async () => {
  const server = sampleServer({
    pageCount: 40,
    facts: [{ id: 'own', name: 'Hợp đồng thật', field: 'contract.similar_value', value: 2e9, confirmed: true }],
    extractions: [{ status: 'DONE' }],
    bids: [{ id: 'b', dossierLocked: false }],
    bidFiles: FILE_NAMES.map((fileName) => ({ fileName })),
  });
  await runSample(server.deps, DATA, ADMIN);
  assert.deepEqual(server.writes(), []);
});

// Một cú bấm sẽ trộn 4 file giả vào hồ sơ thật, vì khối hướng dẫn chỉ xét file mẫu còn thiếu.
test('hồ sơ gói mẫu chỉ có file thật của công ty thì không mời dùng dữ liệu mẫu', () => {
  const bids = [{ dossierLocked: false, tender: { code: 'IB2500123582' } }];
  assert.equal(shouldShowGuide(bids, [{ fileName: 'don-du-thau-that.pdf' }]), false);
});

test('hồ sơ chỉ có file thật của công ty thì chuỗi mẫu không tải file giả vào', async () => {
  const own = [{ fileName: 'don-du-thau-that.pdf' }];
  const server = sampleServer({ bids: [{ id: 'b', dossierLocked: false }], bidFiles: own });
  await runSample(server.deps, DATA, ADMIN);
  assert.ok(!server.names().includes('uploadBidFile'));
  assert.deepEqual(server.state.bidFiles, own);
});

const joined = async (bids) => {
  const server = sampleServer({ bids });
  const moved = [];
  server.deps.joinBid = async (id) => void moved.push(id);
  await runSample(server.deps, DATA, ADMIN);
  return moved;
};

test('gói mẫu đang SAVED thì chuyển sang đang soạn, trạng thái khác để nguyên', async () => {
  assert.deepEqual(await joined([{ id: 'b', dossierLocked: false, status: 'SAVED' }]), ['b']);
  for (const status of ['PREPARING', 'SUBMITTED', 'WON', 'LOST']) {
    assert.deepEqual(await joined([{ id: 'b', dossierLocked: status !== 'PREPARING', status }]), [], status);
  }
});

test('chuyển trạng thái lỗi: báo bước "bid", bấm lại thì chuyển tiếp, không tạo bid thứ hai', async () => {
  const server = sampleServer();
  const createBid = server.deps.createBid;
  server.deps.createBid = async (id) => {
    await createBid(id);
    server.state.bids[0].status = 'SAVED';
    return { ...server.state.bids[0] };
  };
  server.deps.joinBid = async () => {
    throw new Error('Mất mạng.');
  };
  await assert.rejects(runSample(server.deps, DATA, ADMIN), (e) => e.step === 'bid');
  server.deps.joinBid = async () => void (server.state.bids[0].status = 'PREPARING');
  await runSample(server.deps, DATA, ADMIN);
  assert.equal(server.state.bids.length, 1);
  assert.equal(server.state.bids[0].status, 'PREPARING');
});

test('đang chạy thì không mở chuỗi thứ hai của cùng người; người khác không bị dính', async () => {
  let finish;
  let runs = 0;
  const work = () => {
    runs += 1;
    return new Promise((resolve) => (finish = resolve));
  };
  const first = startRun('u1', work);
  assert.equal(await startRun('u1', work), undefined);
  assert.equal(runs, 1);
  assert.ok(runState('u1').step);
  assert.equal(runState('u2').step, undefined);
  finish('xong');
  assert.equal(await first, 'xong');
  assert.equal(runState('u1').step, undefined);
});

test('lần chạy lỗi: giữ lời báo để quay lại trang vẫn thấy', async () => {
  assert.equal(await startRun('u3', async () => Promise.reject(new Error('Hỏng.'))), undefined);
  assert.deepEqual(runState('u3'), { error: 'Hỏng.' });
});

test('phiên đổi giữa chừng thì không gọi thêm API nào', async () => {
  let same = true;
  let calls = 0;
  const deps = guardDeps({ write: async () => (calls += 1) }, () => same);
  await deps.write();
  same = false;
  await assert.rejects(deps.write(), /Phiên đăng nhập đã đổi/);
  assert.equal(calls, 1);
});
