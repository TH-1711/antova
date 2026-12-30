import { useState } from 'react';
import { addDossierFile, removeDossierFile, type DossierFile } from '@/lib/dossierFiles';

async function readFile(file: File) {
  try {
    const item = { name: file.name, text: await file.text() };
    return { item, error: addDossierFile([], item).error };
  } catch {
    return { item: null, error: `Không đọc được ${file.name}. Kiểm tra file rồi chọn lại.` };
  }
}

/** Danh sách file đã chọn, và lời báo cho những file không dùng được ở lần chọn gần nhất. */
export function useDossierFiles() {
  const [files, setFiles] = useState<DossierFile[]>([]);
  const [error, setError] = useState('');

  async function add(picked: File[]) {
    const read = await Promise.all(picked.map(readFile));
    setFiles((list) => read.reduce((all, r) => (r.item ? addDossierFile(all, r.item).files : all), list));
    setError(read.map((r) => r.error).filter(Boolean).join(' '));
  }

  const remove = (name: string) => setFiles((list) => removeDossierFile(list, name));

  return { files, error, add, remove };
}
