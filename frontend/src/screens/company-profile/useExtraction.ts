import { useState } from 'react';
import { fileApi, type CapabilityFile, type FileExtraction } from '@/lib/capabilities';
import { useAction } from '@/lib/useAction';

/** Lần trích đang xem. Chỉ gọi khi bấm nút, vì mỗi lần gọi AI thật đều tốn tiền. */
export function useExtraction() {
  const [file, setFile] = useState<CapabilityFile>();
  const [result, setResult] = useState<FileExtraction>();
  // Đổi số lần thì danh sách đề xuất bắt đầu lại, không giữ dấu đã lưu của lần trước.
  const [run, setRun] = useState(0);
  const action = useAction();

  function start(next: CapabilityFile) {
    if (action.pending) return;
    setFile(next);
    setResult(undefined);
    setRun((n) => n + 1);
    void action.run(async () => setResult(await fileApi.extract(next.id)));
  }

  return { file, result, run, pending: action.pending, error: action.error, start };
}

export type Extraction = ReturnType<typeof useExtraction>;
