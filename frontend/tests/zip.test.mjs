// M2-21: tạo ZIP trong trình duyệt (lib/zip.ts). Đọc lại bằng helpers/readZip.mjs và zipfile của Python.
import test from 'node:test';
import assert from 'node:assert/strict';
import { crc32 as nodeCrc32 } from 'node:zlib';
import { crc32, zipStore } from '../src/lib/zip.ts';
import { bytes } from './helpers/fixtures.mjs';
import { readZip, unzipWithPython } from './helpers/readZip.mjs';

const everyByte = Uint8Array.from({ length: 200_000 }, (_, i) => (i * 7 + (i >> 8)) & 0xff);
const SAMPLE = [
  { name: 'muc-luc.txt', data: bytes('Mục lục\n') },
  { name: 'ban-nhap/1-Đơn dự thầu.txt', data: bytes('AI soạn\nKính gửi') },
  { name: 'tep-dinh-kem/Bảng giá (2).xlsx', data: everyByte },
  { name: 'tep-dinh-kem/rỗng.bin', data: new Uint8Array(0) },
  // Nội dung chứa chữ ký ZIP, như khi đính kèm một file .docx.
  { name: 'tep-dinh-kem/long.zip', data: Uint8Array.from([0x50, 0x4b, 3, 4, 0x50, 0x4b, 5, 6, 0, 0]) },
];
const plain = (entries) => entries.map((e) => ({ name: e.name, data: Uint8Array.from(e.data) }));

test('crc32: giá trị chuẩn, không dấu', () => {
  assert.equal(crc32(new Uint8Array(0)), 0);
  assert.equal(crc32(bytes('a')), 0xe8b7be43);
  assert.equal(crc32(bytes('123456789')), 0xcbf43926);
  assert.equal(crc32(new Uint8Array(32).fill(0xff)), 0xff6cab0b);
});

test('crc32: khớp zlib với dữ liệu lớn và view lệch đầu', () => {
  assert.equal(crc32(everyByte), nodeCrc32(everyByte));
  const view = everyByte.subarray(3, 1003);
  assert.equal(crc32(view), nodeCrc32(view));
});

test('zipStore: đúng cấu trúc, giữ nguyên tên, thứ tự và dữ liệu', () => {
  const zip = zipStore(SAMPLE);
  assert.ok(zip instanceof Uint8Array);
  assert.ok(zip.buffer instanceof ArrayBuffer);
  assert.equal(zip.byteLength, zip.buffer.byteLength, 'không trả view trên bộ đệm thừa, Blob sẽ lấy nhầm');
  assert.deepEqual(plain(readZip(zip)), plain(SAMPLE));
});

test('zipStore: đầu file là local header', () => {
  const zip = zipStore(SAMPLE);
  assert.deepEqual([...zip.subarray(0, 4)], [0x50, 0x4b, 0x03, 0x04]);
});

test('zipStore: danh sách rỗng vẫn là zip hợp lệ', () => {
  const zip = zipStore([]);
  assert.equal(zip.length, 22);
  assert.deepEqual(readZip(zip), []);
});

test('zipStore: dữ liệu là subarray thì chỉ lấy đúng đoạn', () => {
  const backing = bytes('xxxNỘI DUNGyyy');
  const view = backing.subarray(3, backing.length - 3);
  const [entry] = readZip(zipStore([{ name: 'a.txt', data: view }]));
  assert.equal(new TextDecoder().decode(entry.data), 'NỘI DUNG');
});

test('zipStore: nhiều file', () => {
  const many = Array.from({ length: 300 }, (_, i) => ({ name: `f/${i}.txt`, data: bytes(`số ${i}`) }));
  assert.deepEqual(plain(readZip(zipStore(many))), plain(many));
});

test('zipStore: ghi ngày theo tham số now, cùng đầu vào cho cùng kết quả', () => {
  const now = new Date(2027, 0, 15, 12, 30, 20);
  const zip = zipStore(SAMPLE, now);
  assert.deepEqual(zipStore(SAMPLE, now), zip);
  for (const { date } of readZip(zip)) {
    assert.deepEqual([1980 + (date >> 9), (date >> 5) & 15, date & 31], [2027, 1, 15]);
  }
});

test('zipStore: không truyền now thì ngày vẫn hợp lệ', () => {
  const [entry] = readZip(zipStore([{ name: 'a', data: bytes('a') }]));
  const month = (entry.date >> 5) & 15;
  assert.ok(month >= 1 && month <= 12);
  assert.ok((entry.date & 31) >= 1);
});

test('zipStore: công cụ giải nén ngoài đọc được, tên tiếng Việt không vỡ', (t) => {
  const unzipped = unzipWithPython(zipStore(SAMPLE));
  if (!unzipped) return t.skip('máy không có Python');
  assert.deepEqual(plain(unzipped), plain(SAMPLE));
  assert.deepEqual(unzipWithPython(zipStore([])), []);
});
