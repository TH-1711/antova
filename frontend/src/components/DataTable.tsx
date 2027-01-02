import type { ReactNode } from 'react';

export type Column<T> = {
  key: string;
  header: string;
  cell: (row: T) => ReactNode;
  /** Chữ dài để trống (căn trái), chữ ngắn và ngày căn giữa, số căn phải. Tiêu đề cột luôn căn giữa. */
  align?: 'center' | 'right' | 'count';
};

/** Chữ trần cũng cần một phần tử bọc để cắt được. */
const boxed = (content: ReactNode) => (typeof content === 'string' ? <span>{content}</span> : content);

// `right` (tiền, dung lượng) co cột vừa nội dung để tiêu đề nằm ngay trên số.
// `count` (số đếm ngắn) nằm giữa cột, các chữ số vẫn thẳng hàng bên phải.
const ALIGN = {
  left: '',
  center: 'md:cell-center',
  right: 'tabular-nums md:w-px md:text-right',
  count: 'tabular-nums md:cell-center',
};

type Props<T> = {
  caption: string;
  columns: readonly Column<T>[];
  rows: readonly T[];
  rowKey: (row: T) => string;
};

/** Bảng trên màn hình rộng, tự xếp thành thẻ có nhãn trên điện thoại. */
export function DataTable<T>({ caption, columns, rows, rowKey }: Props<T>) {
  return (
    <div className="border-line rounded-panel min-w-0 overflow-x-auto md:border">
      <table className="block w-full text-left md:table">
        <caption className="sr-only">{caption}</caption>
        <thead className="sr-only md:not-sr-only md:table-header-group">
          <tr className="border-line bg-canvas text-muted border-b text-xs">
            {columns.map((c) => (
              <th key={c.key} scope="col" className={`px-3 py-2.5 text-center font-bold whitespace-nowrap`}>
                {c.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="block md:table-row-group">
          {rows.map((row) => (
            <tr key={rowKey(row)} className="border-line block border-b py-3 last:border-0 md:table-row md:py-0">
              {columns.map((c) => (
                <td
                  key={c.key}
                  className={`grid grid-cols-[7.5rem_1fr] gap-2 py-1 align-middle md:table-cell md:px-3 md:py-3 ${ALIGN[c.align ?? 'left']}`}
                >
                  <span className="text-muted text-sm md:hidden" aria-hidden="true">
                    {c.header}
                  </span>
                  <div className="cell-clip min-w-0">
                    {c.align === 'count' ? (
                      <div className="mx-auto w-8 text-right">{c.cell(row)}</div>
                    ) : (
                      boxed(c.cell(row))
                    )}
                  </div>
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
