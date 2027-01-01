# REL-02: testcase "Dùng dữ liệu mẫu"

## Hợp đồng để code theo

`frontend/src/lib/sampleRun.ts`: phần điều phối thuần. Chỉ `import type`, không dùng parameter property hay `enum` (Node nạp thẳng file khi test).

```ts
export const SAMPLE_CODE = 'IB2500123582';
export const SAMPLE_FILE_NAMES: readonly string[]; // 4 file 1..4, đúng thứ tự
export const SAMPLE_FACT = { kind: 'CONTRACT', name: '[Mẫu] …', field: 'contract.similar_value', value: 720_000_000, unit: 'VND' };
export const SAMPLE_EVIDENCE: { name: string; content: string }; // tên "[Mẫu]….pdf", nội dung mở đầu "%PDF-"
export const SAMPLE_STEPS: Record<SampleStep, string>; // tên bước để báo tiến độ và lỗi
export type SampleStep = 'tender' | 'document' | 'capability' | 'extraction' | 'bid' | 'files';
export class SampleError extends Error { step: SampleStep } // message chứa message của lỗi gốc
export type SampleData = { hsmt: string; files: readonly { name: string; content: string }[] }; // hsmt đã có \f
export type SampleDeps = {
  findTenders(q: string): Promise<readonly { id: string; code: string }[]>;
  documentPageCount(tenderId: string): Promise<number>;
  saveDocument(tenderId: string, content: string): Promise<unknown>;
  listFacts(): Promise<readonly { id: string; name: string; field: string; value: number | null; confirmed: boolean; evidence?: readonly unknown[] }[]>;
  listEvidenceFiles(): Promise<readonly { id: string; fileName: string }[]>;
  uploadEvidence(name: string, content: string): Promise<{ id: string }>;
  createFact(input: FactInput): Promise<{ id: string }>; // FactInput của lib/capabilities
  confirmFact(id: string): Promise<unknown>;
  listExtractions(tenderId: string): Promise<readonly { status: 'PENDING' | 'DONE' | 'FAILED' }[]>;
  requestExtraction(tenderId: string): Promise<unknown>;
  listBids(tenderId: string): Promise<readonly { id: string; dossierLocked: boolean; status?: string }[]>;
  createBid(tenderId: string): Promise<{ id: string; dossierLocked: boolean; status?: string }>;
  joinBid(bidId: string): Promise<unknown>; // chuyển SAVED sang PREPARING
  listBidFiles(bidId: string): Promise<readonly { fileName: string }[]>;
  uploadBidFile(bidId: string, name: string, content: string): Promise<unknown>;
};
export function runSample(
  deps: SampleDeps, data: SampleData, user: { isAdmin: boolean }, onStep?: (step: SampleStep) => void,
): Promise<{ tenderId: string }>;
export function shouldShowGuide(
  bids: readonly { dossierLocked: boolean; tender: { code: string } }[],
  sampleBidFiles: readonly { fileName: string }[] | undefined,
): boolean;
```

`frontend/src/lib/sampleRunStore.ts`: lần chạy đang dở, cũng chỉ `import type`.

```ts
export type RunState = { step?: SampleStep; error: string }; // có step là đang chạy
export function runState(owner: string): RunState;
export function subscribeRuns(notify: () => void): () => void;
export function startRun<T>(owner: string, work: (onStep: (step: SampleStep) => void) => Promise<T>): Promise<T | undefined>;
export function guardDeps<T extends object>(deps: T, stillOwner: () => boolean): T;
```

Đi kèm:

- `frontend/src/lib/sample.ts` nối `SampleDeps` với API thật và nạp `?raw` từ `src/assets/sample/`.
- `pagedText.ts` chuyển từ `screens/tender-detail/` sang `lib/`; `hsmt = toPagedText(raw)`.
- Mock AI trả `metric: 'similar_contract_value'` (không phải `contract.similar_value`, đó là `field` của chỉ số).

## Luồng đúng

| # | Tình huống | Mong đợi | Test |
|---|---|---|---|
| 1 | Công ty mới, ADMIN bấm nút | HSMT, minh chứng, chỉ số đã xác nhận, bid, 4 file; mở màn yêu cầu | `sampleRun`, `SampleFlowTest` |
| 2 | Lưu HSMT | Máy chủ tự trích, không gọi trích lần nữa | `sampleRun`, `SampleFlowTest` |
| 3 | Xác nhận 2 yêu cầu rồi chấm | Hợp đồng "Không đạt" (720 < 900 triệu), bảo lãnh "Chưa rõ", chưa nộp được | `test_sample_mock.py` |
| 4 | Trang 23, 51 | Câu trích nằm đúng trang, qua được cổng chống bịa | `sampleAssets`, `test_sample_mock.py` |

## Biên

| # | Tình huống | Mong đợi |
|---|---|---|
| 5 | Bấm 2 lần | Lần hai không ghi gì |
| 6 | Đã nạp HSMT | Không ghi đè |
| 7 | Đã có lần trích DONE hoặc PENDING | Không trích lại; chỉ FAILED thì trích lại |
| 8 | Đã có chỉ số (không phải mẫu) | Không thêm |
| 9 | Chỉ số mẫu tạo rồi nhưng chưa xác nhận | Xác nhận nốt; người dùng đã sửa giá trị thì để nguyên |
| 10 | Nạp dở, bấm lại | Chỉ tải file thiếu tên; không ghi đè file cùng tên |
| 11 | STAFF | Không gọi `/capabilities/**`; các bước khác chạy |
| 12 | Hướng dẫn | Hiện khi chưa có bid, hoặc bid mẫu chưa khóa còn thiếu file; đang tải thì ẩn (`sampleAssets`) |
| 12a | Hồ sơ gói mẫu chỉ có file thật của công ty | Ẩn khối, không tải file mẫu (`sampleReview`) |
| 12b | Bid gói mẫu đang `SAVED` | Chuyển `PREPARING`; trạng thái khác để nguyên (`sampleReview`) |
| 12c | Chỉ số mẫu đã bị gỡ minh chứng | Không xác nhận, không tạo thêm (`sampleReview`) |
| 12d | Công ty đã có đủ dữ liệu | Không ghi gì (`sampleReview`) |
| 12e | Đang chạy mà bấm tiếp (cùng người) | Không mở chuỗi thứ hai; người khác không bị dính (`sampleReview`) |
| 12f | Lần chạy lỗi rồi quay lại trang | Còn thấy lời báo (`sampleReview`) |
| 12g | Đổi phiên đăng nhập giữa chừng | Không gọi thêm API (`sampleReview`) |

## Lỗi

| # | Tình huống | Mong đợi |
|---|---|---|
| 13 | Không có gói mẫu (hoặc chỉ có mã gần giống) | `SampleError` bước `tender`, có mã gói, không ghi gì |
| 14 | Máy chủ hoặc AI lỗi ở bất kỳ lời gọi nào | Báo đúng bước, dừng; bấm lại thì xong, không nhân đôi |
| 14a | Chuyển trạng thái gói lỗi | Báo bước `bid`; bấm lại thì chuyển tiếp, không tạo bid thứ hai (`sampleReview`) |
| 15 | Hồ sơ đã khóa | Không tải file, vẫn mở gói |

## Phân quyền

| # | Tình huống | Mong đợi |
|---|---|---|
| 16 | Công ty B xem gói mẫu | Không thấy HSMT, trang, lần trích, yêu cầu, bid, file, chỉ số, minh chứng của A (`SampleIsolationTest`) |
| 17 | STAFF gọi kho năng lực | 403 |

## Xem tay (chưa có test tự động)

- Nút khóa khi đang chạy (bấm đúp không chạy hai chuỗi song song); báo bước đang làm và lỗi có nút thử lại.
- `BidAction` có trạng thái đang tải; khối hướng dẫn ở 390px và 1440px.
- AI tắt: bấm nút, màn yêu cầu hiện lỗi trích, trích lại được.
- Công ty đã đặt khẩu vị loại gói mẫu: `GET /tenders?q=` không trả gói đó.

## Lệnh

```
cd frontend && node --test "tests/**/*.test.mjs"
mvn -o -f backend/pom.xml test -Dtest='Sample*Test'   # cần JAVA_HOME trỏ JDK 21
cd ai-service && .venv/Scripts/python -m pytest -q tests/test_sample_mock.py tests/test_api.py
```
