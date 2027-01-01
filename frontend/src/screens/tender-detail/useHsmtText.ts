import { useState } from 'react';
import { toPagedText } from '@/lib/pagedText';

const countPages = (text: string) => toPagedText(text).split('\f').filter((page) => page.trim()).length;

/** Chữ HSMT đang soạn, và tên file đã chọn kèm số trang có chữ. */
export function useHsmtText() {
  const [text, setText] = useState('');
  const [fileName, setFileName] = useState('');

  async function read(file: File) {
    setText(await file.text());
    setFileName(file.name);
  }

  return { text, setText, read, picked: fileName && `${fileName} (${countPages(text)} trang có chữ)` };
}
