/** Chữ cái đầu của lĩnh vực trong vòng tròn tím nhạt, đứng đầu một gói thầu. Chỉ để trang trí. */
export function Monogram({ text }: { text: string }) {
  return (
    <span aria-hidden="true" className="bg-wash text-primary grid size-9 shrink-0 place-items-center rounded-full font-bold">
      {text.charAt(0)}
    </span>
  );
}
