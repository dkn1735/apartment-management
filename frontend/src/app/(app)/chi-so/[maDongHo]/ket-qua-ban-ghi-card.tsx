"use client";

import { ArrowRight, CheckCircle2, Pencil } from "lucide-react";
import { KeyValueList } from "@/components/data/key-value-list";
import { StatusBadge } from "@/components/data/status-badge";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardFooter, CardHeader } from "@/components/ui/card";
import { formatChiSo, formatKyHienTai, toneTrangThaiGhi, type BanGhiChiSo } from "@/lib/chi-so";
import { EMPTY_VALUE, formatNgayGio } from "@/lib/format";

type KetQuaBanGhiCardProps = {
  banGhi: BanGhiChiSo;
  laVuaLuu: boolean;
  choPhepSua: boolean;
  coNutTiepTheo: boolean;
  dangDiTiep: boolean;
  dangMoSua: boolean;
  onDongHoTiepTheo: () => void;
  onBatDauSua: () => void;
};

/**
 * Hiển thị bản ghi chỉ số kỳ hiện tại hoặc kết quả vừa lưu (spec 0018, AC-15, AC-17, AC-19).
 */
export function KetQuaBanGhiCard({
  banGhi,
  laVuaLuu,
  choPhepSua,
  coNutTiepTheo,
  dangDiTiep,
  dangMoSua,
  onDongHoTiepTheo,
  onBatDauSua,
}: KetQuaBanGhiCardProps) {
  const choXacMinh = banGhi.trangThaiGhi === "Chờ xác minh ngoại lệ" || banGhi.luongTieuThu === null;
  const tieuDe = laVuaLuu ? "Đã lưu chỉ số kỳ này" : "Bản ghi chỉ số kỳ hiện tại";
  const kyHienTai = formatKyHienTai(banGhi.kyGhiChiSo) ?? banGhi.kyGhiChiSo;

  const items = [
    { label: "Kỳ ghi", value: kyHienTai },
    { label: "Chỉ số kỳ trước", value: formatChiSo(banGhi.chiSoKyTruoc) },
    { label: "Chỉ số hiện tại", value: formatChiSo(banGhi.chiSoHienTai) },
    {
      label: "Lượng tiêu thụ",
      value: choXacMinh ? "Chờ xác minh, chưa tính tiêu thụ" : formatChiSo(banGhi.luongTieuThu),
    },
    {
      label: "Trạng thái ghi",
      value: (
        <div className="flex flex-wrap items-center gap-2 sm:justify-end">
          <StatusBadge tone={toneTrangThaiGhi(banGhi.trangThaiGhi)}>{banGhi.trangThaiGhi}</StatusBadge>
          {banGhi.tangBatThuong && <StatusBadge tone="warning">Tăng bất thường</StatusBadge>}
        </div>
      ),
    },
    ...(banGhi.ghiChu
      ? [{ label: "Ghi chú", value: <span className="whitespace-pre-line">{banGhi.ghiChu}</span> }]
      : []),
    {
      label: "Người ghi",
      value: `${banGhi.hoTenNguoiGhi} · ${formatNgayGio(banGhi.thoiGianGhi)}`,
    },
    ...(banGhi.suaLuc
      ? [
          {
            label: "Cập nhật gần nhất",
            value: `${banGhi.hoTenNguoiSua ?? EMPTY_VALUE} · ${formatNgayGio(banGhi.suaLuc)}`,
          },
          ...(banGhi.lyDoChinhSua
            ? [{ label: "Lý do chỉnh sửa", value: <span className="whitespace-pre-line">{banGhi.lyDoChinhSua}</span> }]
            : []),
        ]
      : []),
  ];

  return (
    <Card className="max-w-2xl">
      <CardHeader>
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="type-card-title">{tieuDe}</h2>
          <span className="type-caption text-muted-foreground">{banGhi.maBanGhi}</span>
        </div>
      </CardHeader>
      <CardContent className="gap-4">
        {laVuaLuu && (
          <Alert tone={choXacMinh || banGhi.tangBatThuong ? "warning" : "success"} role="status">
            <CheckCircle2 aria-hidden="true" />
            <AlertTitle>
              {choXacMinh
                ? "Chờ xác minh, chưa tính tiêu thụ"
                : banGhi.tangBatThuong
                  ? `Đã ghi nhận lượng tiêu thụ ${formatChiSo(banGhi.luongTieuThu)} (tăng bất thường)`
                  : `Lượng tiêu thụ kỳ này: ${formatChiSo(banGhi.luongTieuThu)}`}
            </AlertTitle>
            <AlertDescription>
              {choXacMinh
                ? "Bản ghi đã lưu ở trạng thái chờ xác minh ngoại lệ."
                : "Bạn có thể chuyển sang đồng hồ tiếp theo hoặc bấm Sửa nếu phát hiện nhầm lẫn."}
            </AlertDescription>
          </Alert>
        )}
        <KeyValueList variant="striped" items={items} />
      </CardContent>
      {(coNutTiepTheo || choPhepSua) && (
        <CardFooter>
          {coNutTiepTheo && (
            <Button type="button" size="lg" loading={dangDiTiep} onClick={onDongHoTiepTheo}>
              Đồng hồ tiếp theo
              <ArrowRight aria-hidden="true" />
            </Button>
          )}
          {choPhepSua && (
            <Button type="button" variant="outline" size="lg" loading={dangMoSua} onClick={onBatDauSua}>
              <Pencil aria-hidden="true" />
              Sửa
            </Button>
          )}
        </CardFooter>
      )}
    </Card>
  );
}
