// Đọc lại ZIP theo đặc tả, không dùng mã đang được test. Sai cấu trúc chỗ nào thì ném lỗi chỗ đó.
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { crc32 } from 'node:zlib';

const LOCAL = 0x04034b50;
const CENTRAL = 0x02014b50;
const END = 0x06054b50;
const UTF8_FLAG = 0x0800;
const DESCRIPTOR_FLAG = 0x0008;

const utf8 = new TextDecoder('utf-8', { fatal: true });

function endRecord(buf) {
  assert.ok(buf.length >= 22, 'zip ngắn hơn end record');
  const at = buf.length - 22;
  assert.equal(buf.readUInt32LE(at), END, 'không thấy end record ở cuối file');
  assert.equal(buf.readUInt16LE(at + 4), 0, 'số đĩa');
  assert.equal(buf.readUInt16LE(at + 6), 0, 'đĩa chứa central directory');
  assert.equal(buf.readUInt16LE(at + 8), buf.readUInt16LE(at + 10), 'số mục trên đĩa khác tổng số mục');
  assert.equal(buf.readUInt16LE(at + 20), 0, 'độ dài comment');
  const size = buf.readUInt32LE(at + 12);
  const offset = buf.readUInt32LE(at + 16);
  assert.equal(offset + size, at, 'central directory không nằm sát end record');
  return { count: buf.readUInt16LE(at + 10), offset };
}

/** Các trường giống nhau giữa local header và central directory, bắt đầu từ ô cờ. */
function commonFields(buf, at) {
  return {
    flags: buf.readUInt16LE(at),
    method: buf.readUInt16LE(at + 2),
    time: buf.readUInt16LE(at + 4),
    date: buf.readUInt16LE(at + 6),
    crc: buf.readUInt32LE(at + 8),
    compressedSize: buf.readUInt32LE(at + 12),
    size: buf.readUInt32LE(at + 16),
    nameLength: buf.readUInt16LE(at + 20),
    extraLength: buf.readUInt16LE(at + 22),
  };
}

function centralEntry(buf, at) {
  assert.equal(buf.readUInt32LE(at), CENTRAL, 'sai chữ ký central directory');
  const fields = commonFields(buf, at + 8);
  const nameEnd = at + 46 + fields.nameLength;
  return {
    ...fields,
    name: utf8.decode(buf.subarray(at + 46, nameEnd)),
    localOffset: buf.readUInt32LE(at + 42),
    next: nameEnd + fields.extraLength + buf.readUInt16LE(at + 32),
  };
}

function localData(buf, central) {
  const at = central.localOffset;
  assert.equal(buf.readUInt32LE(at), LOCAL, `sai chữ ký local header: ${central.name}`);
  const local = commonFields(buf, at + 6);
  for (const key of ['flags', 'method', 'time', 'date', 'crc', 'compressedSize', 'size', 'nameLength']) {
    assert.equal(local[key], central[key], `local và central lệch "${key}": ${central.name}`);
  }
  assert.equal(utf8.decode(buf.subarray(at + 30, at + 30 + local.nameLength)), central.name);
  const start = at + 30 + local.nameLength + local.extraLength;
  return { data: buf.subarray(start, start + central.size), end: start + central.size };
}

function checkEntry(central, data) {
  assert.equal(central.flags & UTF8_FLAG, UTF8_FLAG, `thiếu cờ UTF-8: ${central.name}`);
  assert.equal(central.flags & DESCRIPTOR_FLAG, 0, `không dùng data descriptor: ${central.name}`);
  assert.equal(central.method, 0, `phải là store: ${central.name}`);
  assert.equal(central.compressedSize, central.size, `hai kích thước phải bằng nhau: ${central.name}`);
  assert.equal(data.length, central.size, `thiếu dữ liệu: ${central.name}`);
  assert.equal(central.crc, crc32(data), `sai CRC: ${central.name}`);
}

/** Trả về các mục theo thứ tự central directory. */
export function readZip(zip) {
  const buf = Buffer.from(zip.buffer, zip.byteOffset, zip.byteLength);
  const end = endRecord(buf);
  const entries = [];
  let at = end.offset;
  let expectedLocal = 0;
  for (let i = 0; i < end.count; i += 1) {
    const central = centralEntry(buf, at);
    assert.equal(central.localOffset, expectedLocal, `local header không liền nhau: ${central.name}`);
    const local = localData(buf, central);
    checkEntry(central, local.data);
    entries.push({ name: central.name, data: new Uint8Array(local.data), date: central.date, time: central.time });
    at = central.next;
    expectedLocal = local.end;
  }
  assert.equal(expectedLocal, end.offset, 'có byte thừa trước central directory');
  assert.equal(at, buf.length - 22, 'số mục không khớp kích thước central directory');
  return entries;
}

const PYTHON_UNZIP = [
  'import io, json, sys, zipfile',
  'z = zipfile.ZipFile(io.BytesIO(sys.stdin.buffer.read()))',
  'bad = z.testzip()',
  'assert bad is None, bad',
  'print(json.dumps([[n, z.read(n).hex()] for n in z.namelist()]))',
].join('\n');

/** Giải nén bằng zipfile của Python. Trả null khi máy không có Python. */
export function unzipWithPython(zip) {
  const result = spawnSync('python', ['-I', '-c', PYTHON_UNZIP], { input: zip, maxBuffer: 64 * 1024 * 1024 });
  if (result.error?.code === 'ENOENT') return null;
  assert.equal(result.status, 0, `Python không giải nén được: ${result.stderr}`);
  return JSON.parse(result.stdout.toString()).map(([name, hex]) => ({ name, data: new Uint8Array(Buffer.from(hex, 'hex')) }));
}
