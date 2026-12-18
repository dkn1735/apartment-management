"use client";

import { useQuery } from "@tanstack/react-query";
import { Download, Film, Play } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { AnhXemLon } from "@/components/data/anh-xem-lon";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { Spinner } from "@/components/ui/spinner";
import type { ApiError } from "@/lib/api/api";
import { khoaTepPhieuHoTro, layTepPhieuHoTro, type TepDinhKemPhieu } from "@/lib/phieu-ho-tro";
import { dungLuongMb, laVideo, tenTaiVe } from "@/lib/tep-dinh-kem";

type TepDinhKemPhieuMucProps = { maTicket: string; tep: TepDinhKemPhieu[] };

/** Mục "Tệp đính kèm" của trang chi tiết: ảnh tự tải, video chỉ tải khi bấm "Phát video" (spec 0039, AC-15). */
export function TepDinhKemPhieuMuc({ maTicket, tep }: TepDinhKemPhieuMucProps) {
  if (tep.length === 0) {
    return <p className="type-body text-muted-foreground">Không có tệp đính kèm</p>;
  }
  return (
    <ul className="flex flex-col gap-4">
      {tep.map((t, chiSo) =>
        laVideo(t.loaiNoiDung) ? (
          <li key={t.maTep}>
            <VideoTep maTicket={maTicket} tep={t} soThuTu={chiSo + 1} />
          </li>
        ) : (
          <li key={t.maTep}>
            <AnhTep maTicket={maTicket} tep={t} soThuTu={chiSo + 1} />
          </li>
        ),
      )}
    </ul>
  );
}

function useTepQuery(maTicket: string, maTep: string, batDau: boolean) {
  return useQuery<Blob, ApiError>({
    queryKey: khoaTepPhieuHoTro(maTicket, maTep),
    queryFn: () => layTepPhieuHoTro(maTicket, maTep),
    enabled: batDau,
    // Một mã tệp đính kèm luôn là cùng một nội dung; tệp lớn không giữ lâu trong bộ nhớ
    staleTime: Infinity,
    gcTime: 60_000,
  });
}

function AnhTep({ maTicket, tep, soThuTu }: { maTicket: string; tep: TepDinhKemPhieu; soThuTu: number }) {
  const anh = useTepQuery(maTicket, tep.maTep, true);
  const [daThuLai, setDaThuLai] = useState(false);

  if (anh.isPending) {
    return (
      <div aria-busy="true">
        <span className="sr-only">Đang tải ảnh {soThuTu}</span>
        <Skeleton className="h-32 w-44" />
      </div>
    );
  }
  if (anh.isError) {
    return (
      <LoiTaiTep
        dangTai={anh.isFetching}
        onThuLai={() => {
          setDaThuLai(true);
          void anh.refetch();
        }}
      />
    );
  }
  return <AnhXemLon blob={anh.data} moTa={`Ảnh minh chứng ${soThuTu} của phiếu ${maTicket}`} nhanFocusNut={daThuLai} />;
}

function VideoTep({ maTicket, tep, soThuTu }: { maTicket: string; tep: TepDinhKemPhieu; soThuTu: number }) {
  const [batDau, setBatDau] = useState(false);
  const [khongPhat, setKhongPhat] = useState(false);
  const video = useTepQuery(maTicket, tep.maTep, batDau);
  const url = useObjectUrl(video.data);
  const trinhPhat = useRef<HTMLVideoElement>(null);
  const nhan = `Video ${soThuTu} (${dungLuongMb(tep.dungLuongByte)} MB)`;

  // Tải xong thì đưa focus vào trình phát, vì nút "Phát video" vừa biến mất
  useEffect(() => {
    if (url) trinhPhat.current?.focus();
  }, [url]);

  if (!batDau) {
    return (
      <div className="flex flex-wrap items-center gap-3 rounded-md border p-3">
        <Film aria-hidden="true" className="size-5 text-muted-foreground" />
        <span className="type-ui">{nhan}</span>
        <Button variant="outline" size="sm" onClick={() => setBatDau(true)}>
          <Play aria-hidden="true" />
          Phát video
          <span className="sr-only"> {soThuTu}</span>
        </Button>
      </div>
    );
  }
  if (video.isError) {
    return <LoiTaiTep dangTai={video.isFetching} onThuLai={() => void video.refetch()} />;
  }
  if (!url) {
    return (
      <div role="status" className="flex items-center gap-2 type-ui text-muted-foreground">
        <Spinner />
        Đang tải video...
      </div>
    );
  }
  return (
    <div className="flex flex-col items-start gap-2">
      {!khongPhat && (
        // Video do cư dân tự quay để minh chứng sự cố, không có phụ đề để gắn
        // eslint-disable-next-line jsx-a11y/media-has-caption
        <video
          ref={trinhPhat}
          src={url}
          controls
          tabIndex={0}
          aria-label={nhan}
          className="max-h-96 w-full max-w-xl rounded-md border bg-muted"
          onError={() => setKhongPhat(true)}
        />
      )}
      {khongPhat && (
        <div className="flex flex-wrap items-center gap-3">
          <p role="alert" className="type-ui text-destructive">
            Trình duyệt không phát được video này.
          </p>
          <Button asChild variant="outline" size="sm">
            <a href={url} download={tenTaiVe(tep.maTep, tep.loaiNoiDung)}>
              <Download aria-hidden="true" />
              Tải về
              <span className="sr-only"> {nhan}</span>
            </a>
          </Button>
        </div>
      )}
    </div>
  );
}

/** Object URL của một blob, thu hồi khi đổi blob hoặc rời trang. */
function useObjectUrl(blob: Blob | undefined): string | null {
  const [url, setUrl] = useState<string | null>(null);
  useEffect(() => {
    if (!blob) return;
    const moi = URL.createObjectURL(blob);
    // Tạo URL trong effect để effect chạy lại không dùng URL đã thu hồi
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setUrl(moi);
    return () => {
      URL.revokeObjectURL(moi);
      setUrl(null);
    };
  }, [blob]);
  return url;
}

function LoiTaiTep({ dangTai, onThuLai }: { dangTai: boolean; onThuLai: () => void }) {
  return (
    <div className="flex flex-wrap items-center gap-3">
      <p role="alert" className="type-ui text-destructive">
        Không tải được tệp
      </p>
      <Button variant="outline" size="sm" loading={dangTai} onClick={onThuLai}>
        Thử lại
      </Button>
    </div>
  );
}
