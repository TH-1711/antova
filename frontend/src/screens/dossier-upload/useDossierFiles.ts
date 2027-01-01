import { useState } from 'react';
import { dossiersApi } from '@/lib/dossiersApi';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';

/** Gửi lần lượt từng file. File lỗi không chặn file còn lại; trả lời báo của các file lỗi. */
async function uploadEach(bidId: string, picked: File[]) {
  const failed: string[] = [];
  for (const file of picked) {
    try {
      await dossiersApi.upload(bidId, file);
    } catch (e) {
      failed.push(`${file.name}: ${e instanceof Error ? e.message : 'Không tải lên được.'}`);
    }
  }
  return failed.join(' ');
}

/** File của hồ sơ trên máy chủ, cùng việc tải lên và xóa. */
export function useDossierFiles(bidId: string) {
  const { data: files, error: loadError, reload } = useQuery(bidId, (signal) => dossiersApi.files(bidId, signal));
  const action = useAction();
  const [uploadError, setUploadError] = useState('');
  const [uploading, setUploading] = useState(false);

  async function add(picked: File[]) {
    setUploading(true);
    setUploadError('');
    setUploadError(await uploadEach(bidId, picked));
    setUploading(false);
    reload();
  }

  async function remove(fileId: string) {
    setUploadError('');
    if (await action.run(() => dossiersApi.removeFile(bidId, fileId))) reload();
  }

  return {
    files,
    loadError,
    reload,
    error: uploadError || action.error,
    uploading,
    removing: action.pending,
    add,
    remove,
  };
}
