// Tạo file ZIP ngay trong trình duyệt, không nén (store), tên file UTF-8.
// Chỉ import type, để Node nạp thẳng file này khi test.

type Entry = { name: string; data: Uint8Array };
type Prepared = { name: Uint8Array; data: Uint8Array; crc: number; offset: number };

const LOCAL_SIZE = 30;
const CENTRAL_SIZE = 46;
const END_SIZE = 22;
const VERSION = 20;
const UTF8_FLAG = 0x0800;

const CRC_TABLE = Uint32Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let bit = 0; bit < 8; bit += 1) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c;
});

export function crc32(data: Uint8Array): number {
  let crc = 0xffffffff;
  for (const byte of data) crc = CRC_TABLE[(crc ^ byte) & 0xff]! ^ (crc >>> 8);
  return (crc ^ 0xffffffff) >>> 0;
}

/** Ngày giờ theo định dạng của MS-DOS mà ZIP dùng. */
function dosStamp(now: Date) {
  const time = (now.getHours() << 11) | (now.getMinutes() << 5) | (now.getSeconds() >> 1);
  const date = ((now.getFullYear() - 1980) << 9) | ((now.getMonth() + 1) << 5) | now.getDate();
  return { time, date };
}

/** Ghi lần lượt các số little-endian (cỡ 2 hoặc 4 byte) bắt đầu từ vị trí at. */
function writeFields(view: DataView, at: number, fields: readonly (readonly [2 | 4, number])[]) {
  let position = at;
  for (const [size, value] of fields) {
    if (size === 2) view.setUint16(position, value, true);
    else view.setUint32(position, value, true);
    position += size;
  }
}

/** Phần giống nhau của local header và central directory. */
function commonFields({ name, data, crc }: Prepared, { time, date }: ReturnType<typeof dosStamp>) {
  return [
    [2, VERSION], [2, UTF8_FLAG], [2, 0], [2, time], [2, date],
    [4, crc], [4, data.length], [4, data.length], [2, name.length], [2, 0],
  ] as const;
}

function prepare(entries: readonly Entry[]) {
  let offset = 0;
  const files = entries.map((entry): Prepared => {
    const name = new TextEncoder().encode(entry.name);
    const file = { name, data: entry.data, crc: crc32(entry.data), offset };
    offset += LOCAL_SIZE + name.length + entry.data.length;
    return file;
  });
  const centralSize = files.reduce((sum, f) => sum + CENTRAL_SIZE + f.name.length, 0);
  return { files, centralOffset: offset, centralSize };
}

export function zipStore(entries: readonly Entry[], now = new Date()): Uint8Array<ArrayBuffer> {
  const { files, centralOffset, centralSize } = prepare(entries);
  const zip = new Uint8Array(centralOffset + centralSize + END_SIZE);
  const view = new DataView(zip.buffer);
  const stamp = dosStamp(now);
  let central = centralOffset;

  for (const file of files) {
    writeFields(view, file.offset, [[4, 0x04034b50], ...commonFields(file, stamp)]);
    zip.set(file.name, file.offset + LOCAL_SIZE);
    zip.set(file.data, file.offset + LOCAL_SIZE + file.name.length);

    // Sau phần chung: không comment, đĩa 0, không thuộc tính, rồi vị trí local header.
    writeFields(view, central, [
      [4, 0x02014b50], [2, VERSION], ...commonFields(file, stamp),
      [2, 0], [2, 0], [2, 0], [4, 0], [4, file.offset],
    ]);
    zip.set(file.name, central + CENTRAL_SIZE);
    central += CENTRAL_SIZE + file.name.length;
  }

  writeFields(view, central, [
    [4, 0x06054b50], [2, 0], [2, 0], [2, files.length], [2, files.length],
    [4, centralSize], [4, centralOffset], [2, 0],
  ]);
  return zip;
}
