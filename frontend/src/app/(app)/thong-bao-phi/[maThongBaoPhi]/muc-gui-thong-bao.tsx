"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { CheckCircle2, Mail, RotateCw } from "lucide-react";
import { useId, useState } from "react";
import { StatusBadge } from "@/components/data/status-badge";
import { EmptyState } from "@/components/feedback/empty-state";
import { SectionHeader } from "@/components/layout/section-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { FieldError } from "@/components/ui/field";
import { Table, TableBody, TableCaption, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";
import { formatNgayGio } from "@/lib/format";
import {
  guiLaiThongBaoPhiMot,
  lamMoiThongBaoPhi,
  toneTrangThaiThu,
  type ThongBaoPhiChiTiet,
  type ThuDaGui,
} from "@/lib/thong-bao-phi";

type MucGuiThongBaoProps = {
  data: ThongBaoPhiChiTiet;
  laKeToan: boolean;
};

function hienThiCuDan(thu: ThuDaGui): string {
  return thu.hoTenCuDan ? `${thu.hoTenCuDan} (${thu.maCuDan})` : thu.maCuDan;
}

/**
 * Mục lịch sử gửi email và nút gửi lại từng thông báo trên chi tiết nhân viên (spec 0026, AC-22, AC-23).
 */
export function MucGuiThongBao({ data, laKeToan }: MucGuiThongBaoProps) {
  const queryClient = useQueryClient();
  const [thongBaoThanhCong, setThongBaoThanhCong] = useState<string | null>(null);
  const [loiGuiLai, setLoiGuiLai] = useState<string | null>(null);

  const baseId = useId();
  const dangGuiNoteId = `${baseId}-dang-gui`;
  const loiId = `${baseId}-loi`;

  const coThuChoGui = data.guiThu.some((thu) => thu.trangThai === "Chờ gửi");
  const duocGuiLai = laKeToan && data.trangThaiPhatHanh !== "Bản nháp";

  const mutation = useMutation({
    mutationFn: () => guiLaiThongBaoPhiMot(data.maThongBaoPhi),
    onSuccess: (ketQua) => {
      setLoiGuiLai(null);
      setThongBaoThanhCong(`Đã đưa thông báo vào hàng đợi gửi lại lần ${ketQua.lanGui} (${ketQua.soThuChoGui} email).`);
      lamMoiThongBaoPhi(queryClient);
    },
    onError: (err) => {
      setThongBaoThanhCong(null);
      if (err instanceof ApiError) {
        setLoiGuiLai(messageFor(err));
      } else {
        setLoiGuiLai("Hệ thống đang gặp sự cố, vui lòng thử lại sau.");
      }
    },
  });

  function xuLyGuiLai() {
    if (coThuChoGui || mutation.isPending) return;
    setThongBaoThanhCong(null);
    setLoiGuiLai(null);
    mutation.mutate();
  }

  const moTaNutIds = [coThuChoGui ? dangGuiNoteId : null, loiGuiLai ? loiId : null].filter(Boolean).join(" ");

  return (
    <Card>
      <CardContent className="flex flex-col gap-4 pt-6">
        <SectionHeader
          title="Gửi thông báo"
          as="h2"
          className="mb-0"
          actions={
            duocGuiLai ? (
              <div className="flex flex-col items-start gap-1.5 sm:items-end">
                <div className="flex flex-wrap items-center gap-3">
                  <Button
                    type="button"
                    variant="outline"
                    loading={mutation.isPending}
                    disabled={coThuChoGui || mutation.isPending}
                    aria-describedby={moTaNutIds || undefined}
                    onClick={xuLyGuiLai}
                  >
                    <RotateCw aria-hidden="true" className="size-4" />
                    Gửi lại thông báo
                  </Button>
                  {coThuChoGui && (
                    <span id={dangGuiNoteId} className="type-caption text-muted-foreground">
                      Đang gửi, vui lòng chờ
                    </span>
                  )}
                </div>
                <FieldError id={loiId}>{loiGuiLai ?? undefined}</FieldError>
              </div>
            ) : undefined
          }
        />

        <div aria-live="polite" aria-atomic="true">
          {thongBaoThanhCong && (
            <Alert tone="success">
              <CheckCircle2 aria-hidden="true" />
              <AlertTitle>Gửi lại thông báo thành công</AlertTitle>
              <AlertDescription>{thongBaoThanhCong}</AlertDescription>
            </Alert>
          )}
        </div>

        {data.guiThu.length === 0 ? (
          <EmptyState
            icon={Mail}
            title="Chưa gửi thông báo nào"
            description="Thông báo phí này chưa phát sinh lượt gửi email nào."
          />
        ) : (
          <div className="overflow-x-auto rounded-md border">
            <Table>
              <TableCaption className="sr-only">Danh sách lượt gửi email của {data.maThongBaoPhi}</TableCaption>
              <TableHeader>
                <TableRow>
                  <TableHead scope="col">Lần gửi</TableHead>
                  <TableHead scope="col">Cư dân</TableHead>
                  <TableHead scope="col">Trạng thái</TableHead>
                  <TableHead scope="col">Lúc xử lý</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {data.guiThu.map((thu) => (
                  <TableRow key={`${thu.lanGui}-${thu.maCuDan}`}>
                    <TableCell className="font-medium">Lần {thu.lanGui}</TableCell>
                    <TableCell>{hienThiCuDan(thu)}</TableCell>
                    <TableCell>
                      <StatusBadge tone={toneTrangThaiThu(thu.trangThai)}>{thu.trangThai}</StatusBadge>
                    </TableCell>
                    <TableCell>{formatNgayGio(thu.xuLyLuc)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
        )}
      </CardContent>
    </Card>
  );
}
