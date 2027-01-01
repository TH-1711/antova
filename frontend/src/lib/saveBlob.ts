/** Lưu nội dung đã có trong trình duyệt thành file tải về. */
export function saveBlob(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  link.click();
  // Trình duyệt cần URL còn sống lúc bắt đầu tải.
  setTimeout(() => URL.revokeObjectURL(url), 10_000);
}
