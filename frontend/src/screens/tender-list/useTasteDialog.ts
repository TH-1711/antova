import { useSearchParams } from 'react-router';

/** Dialog khẩu vị mở theo ?dialog=taste, nằm trên tab đang xem. */
export function useTasteDialog() {
  const [params, setParams] = useSearchParams();
  const opened = new URLSearchParams(params);
  opened.set('dialog', 'taste');

  /** Đóng dialog và giữ nguyên tab. resetPage dùng sau khi lưu, vì số trang cũ có thể không còn. */
  const close = (resetPage = false) => {
    const next = new URLSearchParams(params);
    next.delete('dialog');
    if (resetPage) next.delete('page');
    setParams(next, { replace: true });
  };

  return { isOpen: params.get('dialog') === 'taste', to: `/tenders?${opened}`, close };
}
