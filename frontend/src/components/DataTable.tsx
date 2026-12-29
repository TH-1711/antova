import type { ReactNode } from 'react';

export type Column<T> = {
  key: string;
  header: string;
  cell: (row: T) => ReactNode;
  align?: 'right';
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
    <table className="block w-full text-left md:table">
      <caption className="sr-only">{caption}</caption>
      <thead className="sr-only md:not-sr-only md:table-header-group">
        <tr className="border-line text-muted border-b text-sm">
          {columns.map((c) => (
            <th
              key={c.key}
              scope="col"
              className={`px-3 py-2 font-semibold first:pl-0 last:pr-0 ${c.align === 'right' ? 'text-right' : ''}`}
            >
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
                className={`grid grid-cols-[7.5rem_1fr] gap-2 py-1 align-top md:table-cell md:px-3 md:py-3 md:first:pl-0 md:last:pr-0 ${c.align === 'right' ? 'tabular-nums md:text-right md:whitespace-nowrap' : ''}`}
              >
                <span className="text-muted text-sm md:hidden" aria-hidden="true">
                  {c.header}
                </span>
                <div className="min-w-0 wrap-break-word">{c.cell(row)}</div>
              </td>
            ))}
          </tr>
        ))}
      </tbody>
    </table>
  );
}
