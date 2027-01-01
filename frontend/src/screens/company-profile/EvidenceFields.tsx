import { useState } from 'react';
import { Button } from '@/components/Button';
import { SelectField } from '@/components/SelectField';
import { TextField } from '@/components/TextField';
import { ApiError } from '@/lib/api';
import type { CapabilityFile, Evidence } from '@/lib/capabilities';

/** Đọc các dòng minh chứng trong form. Dòng chưa chọn file thì bỏ, trang để trống là trang 1. */
export function readEvidence(form: FormData): Evidence[] {
  const pages = form.getAll('page').map(String);
  return form.getAll('fileId').map(String).flatMap((fileId, i) => {
    if (!fileId) return [];
    const typed = (pages[i] ?? '').trim();
    const page = typed ? Number(typed) : 1;
    if (!/^\d{0,6}$/.test(typed) || page < 1) {
      throw new ApiError('validation_error', 'Số trang minh chứng là số nguyên, bắt đầu từ 1.');
    }
    return [{ fileId, page }];
  });
}

type Props = { files: CapabilityFile[]; initial: Evidence[] };

export function EvidenceFields({ files, initial }: Props) {
  const [rows, setRows] = useState(() => initial.map((e, key) => ({ ...e, key })));
  const options = [
    { value: '', label: 'Chọn file' },
    ...files.map((f) => ({ value: f.id, label: f.fileName })),
  ];

  function add() {
    setRows((now) => [...now, { fileId: '', page: 1, key: Math.max(-1, ...now.map((r) => r.key)) + 1 }]);
  }

  return (
    <fieldset className="grid min-w-0 gap-3">
      <legend className="mb-2 text-sm font-semibold">Minh chứng</legend>
      {files.length === 0 && (
        <p className="text-muted text-sm">
          Chưa có file nào. Tải giấy tờ ở mục “File minh chứng” trước, rồi quay lại gắn.
        </p>
      )}
      {rows.map((row) => (
        <div key={row.key} className="grid items-end gap-2 sm:grid-cols-[minmax(0,1fr)_6rem_auto]">
          <SelectField label="File" name="fileId" defaultValue={row.fileId} options={options} />
          <TextField label="Trang" name="page" inputMode="numeric" defaultValue={row.page} />
          <Button onClick={() => setRows((now) => now.filter((r) => r.key !== row.key))}>Gỡ minh chứng</Button>
        </div>
      ))}
      {files.length > 0 && rows.length < 20 && (
        <div>
          <Button onClick={add}>Thêm minh chứng</Button>
        </div>
      )}
    </fieldset>
  );
}
