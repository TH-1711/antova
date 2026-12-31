// Test API OCR giấy tờ tùy thân VNPT eKYC (upload file -> /ai/v1/ocr/id).
// Chạy: node scripts/test-ocr.mjs
// Biến bắt buộc: VNPT_ACCESS_TOKEN, VNPT_TOKEN_ID, VNPT_TOKEN_KEY,
//   OCR_FRONT, OCR_BACK (đường dẫn ảnh CCCD mặt trước, mặt sau).
// Tùy chọn: OCR_BASE_URL, OCR_PATH, OCR_EXPECT_ID, OCR_EXPECT_NAME, OCR_EXPECT_DOB.
// Lưu ý: ảnh được gửi tới VNPT và mỗi lần gọi trừ vào quota.
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { basename } from 'node:path'
import { before, describe, test } from 'node:test'

const env = process.env
const BASE_URL = env.OCR_BASE_URL ?? 'https://api.idg.vnpt.vn'
const OCR_PATH = env.OCR_PATH ?? '/ai/v1/ocr/id'
const REQUIRED = ['VNPT_ACCESS_TOKEN', 'VNPT_TOKEN_ID', 'VNPT_TOKEN_KEY', 'OCR_FRONT', 'OCR_BACK']

const missing = REQUIRED.filter((name) => !env[name])
if (missing.length > 0) {
  console.error(`Thiếu biến môi trường: ${missing.join(', ')}`)
  process.exit(1)
}

const authHeaders = () => ({
  Authorization: `Bearer ${env.VNPT_ACCESS_TOKEN.replace(/^bearer\s+/i, '')}`,
  'Token-id': env.VNPT_TOKEN_ID,
  'Token-key': env.VNPT_TOKEN_KEY,
  'mac-address': 'TEST1',
})

async function send(path, options) {
  const response = await fetch(BASE_URL + path, {
    method: 'POST',
    signal: AbortSignal.timeout(65_000),
    ...options,
  })
  const text = await response.text()
  try {
    return { status: response.status, body: JSON.parse(text) }
  } catch {
    return { status: response.status, body: { raw: text } }
  }
}

async function upload(file) {
  const form = new FormData()
  form.set('file', new Blob([await readFile(file)]), basename(file))
  form.set('title', 'ocr-test')
  form.set('description', 'ocr-test')
  const { status, body } = await send('/file-service/v1/addFile', { headers: authHeaders(), body: form })
  assert.equal(status, 200, `Upload lỗi: ${JSON.stringify(body)}`)
  assert.ok(body.object?.hash, 'Upload không trả về hash')
  return body.object.hash
}

const hashes = {}

function ocr(changes = {}, { query = '', headers = {} } = {}) {
  const payload = {
    img_front: hashes.front,
    img_back: hashes.back,
    client_session: `ANDROID_test_28_Simulator_1.0.0_testdevice_${Math.floor(Date.now() / 1000)}`,
    type: -1,
    validate_postcode: true,
    crop_param: '0.14,0.3',
    token: 'ocr-test',
    ...changes,
  }
  return send(OCR_PATH + query, {
    headers: { ...authHeaders(), 'Content-Type': 'application/json', ...headers },
    body: JSON.stringify(payload),
  })
}

function assertError({ status, body }, expectedStatus, codes) {
  assert.equal(status, expectedStatus, JSON.stringify(body))
  if (!codes) return
  // Lỗi kiểm tra trường nằm trong messageFields, lỗi nghiệp vụ nằm ở message.
  const found = [body.message, ...(body.messageFields ?? []).map((field) => field.message)]
  assert.ok(codes.some((code) => found.includes(code)), `Cần ${codes.join('/')}, nhận ${JSON.stringify(body)}`)
}

before(async () => {
  hashes.front = await upload(env.OCR_FRONT)
  hashes.back = await upload(env.OCR_BACK)
})

describe('OCR thành công', () => {
  let result
  before(async () => {
    result = await ocr()
  })

  test('TC01 trả 200 và IDG-00000000', () => {
    assert.equal(result.status, 200, JSON.stringify(result.body))
    assert.equal(result.body.message, 'IDG-00000000')
  })

  test('TC02 có đủ số giấy tờ, họ tên, ngày sinh, loại giấy tờ', () => {
    for (const field of ['id', 'name', 'birth_day', 'card_type']) {
      const value = result.body.object?.[field]
      assert.ok(value && value !== '-', `Trường ${field} trống`)
    }
  })

  test('TC03 đúng với dữ liệu thật trên giấy tờ', (t) => {
    const expected = { id: env.OCR_EXPECT_ID, name: env.OCR_EXPECT_NAME, birth_day: env.OCR_EXPECT_DOB }
    const given = Object.entries(expected).filter(([, value]) => value)
    if (given.length === 0) return t.skip('Chưa đặt OCR_EXPECT_*')
    for (const [field, value] of given) assert.equal(result.body.object?.[field], value, field)
  })

  test('TC04 ảnh tốt không có cảnh báo, mặt trước khớp mặt sau', () => {
    const object = result.body.object ?? {}
    assert.deepEqual(object.general_warning ?? [], [])
    assert.deepEqual(object.warning ?? [], [])
    assert.notEqual(object.tampering?.is_legal, 'no', JSON.stringify(object.tampering))
  })

  test('TC05 không truyền challenge_code thì trả "1111"', () => {
    assert.equal(result.body.challenge_code, '1111')
  })

  test('TC06 trả đúng challenge_code đã truyền', async () => {
    const { body } = await ocr({}, { query: '?challenge_code=ocr2026' })
    assert.equal(body.challenge_code, 'ocr2026')
  })
})

const EMPTY = ['IDG-00010451', 'IDG-00000001']
const FRONT_WRONG = ['IDG-00010448', 'IDG-00010003']
const BACK_WRONG = ['IDG-00010449', 'IDG-00010003']

// [tên, thay đổi body, HTTP mong đợi, mã lỗi chấp nhận]
const ERROR_CASES = [
  ['TC07 thiếu img_front', () => ({ img_front: undefined }), 400, EMPTY],
  ['TC08 img_back rỗng', () => ({ img_back: '' }), 400, EMPTY],
  ['TC09 thiếu client_session', () => ({ client_session: undefined }), 400, EMPTY],
  ['TC10 token dài 256 ký tự', () => ({ token: 'a'.repeat(256) }), 400, ['IDG-00000004']],
  ['TC11 type sai kiểu dữ liệu', () => ({ type: 'abc' }), 400, ['IDG-00010452']],
  ['TC12 type hộ chiếu cho ảnh CCCD', () => ({ type: 5 }), 400, ['IDG-00010445']],
  ['TC13 ảnh mặt sau đặt vào mặt trước', () => ({ img_front: hashes.back }), 400, FRONT_WRONG],
  ['TC14 ảnh mặt trước đặt vào mặt sau', () => ({ img_back: hashes.front }), 400, BACK_WRONG],
]

describe('OCR lỗi đầu vào', () => {
  for (const [name, changes, status, codes] of ERROR_CASES) {
    test(name, async () => assertError(await ocr(changes()), status, codes))
  }

  test('TC15 access token sai trả 401', async () => {
    assertError(await ocr({}, { headers: { Authorization: 'Bearer sai-token' } }), 401)
  })

  test('TC16 sai Content-Type trả 415', async () => {
    assertError(await ocr({}, { headers: { 'Content-Type': 'text/plain' } }), 415)
  })
})
