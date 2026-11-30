"use client";

import { useEffect, useRef } from "react";

type AnhTuBlobProps = { blob: Blob; alt: string; className?: string };

/** Hiện một ảnh nằm trong bộ nhớ qua object URL, thu hồi URL khi đổi ảnh hoặc rời trang. */
export function AnhTuBlob({ blob, alt, className }: AnhTuBlobProps) {
  const ref = useRef<HTMLImageElement>(null);

  // Tạo URL trong effect (không trong lúc render) để effect chạy lại không dùng URL đã thu hồi
  useEffect(() => {
    const url = URL.createObjectURL(blob);
    if (ref.current) ref.current.src = url;
    return () => URL.revokeObjectURL(url);
  }, [blob]);

  // next/image không tối ưu được object URL
  // eslint-disable-next-line @next/next/no-img-element
  return <img ref={ref} alt={alt} className={className} />;
}
