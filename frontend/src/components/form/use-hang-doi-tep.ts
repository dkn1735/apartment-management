"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { CAU_LOI_ANH, LoiXuLyAnh, tenTepJpg, thuNhoAnh } from "@/lib/anh";
import { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";
import { handleAuthError } from "@/lib/api/query-client";
import { boTepChuaGan, TaiTepBiHuy, taiTepPhieuHoTro, type TepDaTaiLen, type TuyChonTaiTep } from "@/lib/phieu-ho-tro";
import { CAU_TEP, phanLoaiTep, TEP_TOI_DA, VIDEO_TOI_DA_BYTE, type LoaiTepChon } from "@/lib/tep-dinh-kem";

export type HamTaiTep = (tep: Blob, tenTep: string, tuyChon: TuyChonTaiTep) => Promise<Pick<TepDaTaiLen, "maTep">>;

export type MucTep = {
  id: number;
  loai: LoaiTepChon;
  /** Tên hiển thị và tên gửi lên (ảnh đã đổi đuôi `.jpg`). */
  ten: string;
  dungLuongByte: number;
  trangThai: "cho" | "dang-tai" | "da-tai" | "loi";
  phanTram: number;
  /** Nội dung sẽ gửi: ảnh sau khi thu nhỏ, video là tệp gốc. Có sau khi xử lý xong. */
  noiDung?: Blob;
  maTep?: string;
  cau?: string;
};

type Goc = { tep: File };

type TuyChonHangDoi = {
  taiLen?: HamTaiTep;
  boTep?: (maTep: string) => Promise<unknown>;
  thuNho?: (tep: File) => Promise<Blob>;
};

export function cauLoiTep(error: unknown): string {
  if (error instanceof LoiXuLyAnh) return error.message;
  if (error instanceof ApiError) {
    if (error.errorCode === "TEP_LOAI_KHONG_HO_TRO") return CAU_TEP.SERVER_SAI_LOAI;
    if (error.errorCode === "PAYLOAD_TOO_LARGE") return CAU_TEP.VIDEO_QUA_LON;
    return messageFor(error);
  }
  return CAU_LOI_ANH.KHONG_DOC_DUOC;
}

/**
 * Hàng đợi tải tệp đính kèm (spec 0039, AC-13): tệp hợp lệ vào hàng đợi và tải lần lượt từng tệp ngay sau
 * khi chọn. Ảnh được thu nhỏ trước khi tải; "Thử lại" gửi lại đúng nội dung đã có. Hủy hay bỏ một tệp đã
 * tải xong thì gọi bỏ tệp ở nền, lỗi của lời gọi đó bị bỏ qua (job dọn sẽ xóa sau 24 giờ).
 */
export function useHangDoiTep({
  taiLen = taiTepPhieuHoTro,
  boTep = boTepChuaGan,
  thuNho = thuNhoAnh,
}: TuyChonHangDoi = {}) {
  const [muc, setMuc] = useState<MucTep[]>([]);
  const [thongBao, setThongBao] = useState<string | null>(null);
  const mucRef = useRef<MucTep[]>([]);
  const goc = useRef(new Map<number, Goc>());
  const huy = useRef(new Map<number, AbortController>());
  const idTiep = useRef(0);

  const capNhat = useCallback((doi: (truoc: MucTep[]) => MucTep[]) => {
    mucRef.current = doi(mucRef.current);
    setMuc(mucRef.current);
  }, []);

  const sua = useCallback(
    (id: number, phan: Partial<MucTep>) => {
      capNhat((truoc) => truoc.map((m) => (m.id === id ? { ...m, ...phan } : m)));
    },
    [capNhat],
  );

  const boNen = useCallback(
    (maTep: string) => {
      void Promise.resolve(boTep(maTep)).catch(() => undefined);
    },
    [boTep],
  );

  const tai = useCallback(
    async (id: number) => {
      const dieuKhien = new AbortController();
      huy.current.set(id, dieuKhien);
      sua(id, { trangThai: "dang-tai", phanTram: 0, cau: undefined });
      try {
        let noiDung = mucRef.current.find((m) => m.id === id)?.noiDung;
        const tep = goc.current.get(id)?.tep;
        if (!noiDung && tep) {
          noiDung = await thuNho(tep);
          if (dieuKhien.signal.aborted) return;
          sua(id, { noiDung });
        }
        if (!noiDung) return;
        const ten = mucRef.current.find((m) => m.id === id)?.ten ?? "tep";
        const ketQua = await taiLen(noiDung, ten, {
          signal: dieuKhien.signal,
          onTienTrinh: (phanTram) => sua(id, { phanTram }),
        });
        if (dieuKhien.signal.aborted || !mucRef.current.some((m) => m.id === id)) {
          // Đã hủy đúng lúc tệp vừa tải xong
          boNen(ketQua.maTep);
          return;
        }
        sua(id, { trangThai: "da-tai", phanTram: 100, maTep: ketQua.maTep });
      } catch (error) {
        if (error instanceof TaiTepBiHuy || dieuKhien.signal.aborted) return;
        // Không đi qua useMutation nên tự báo lỗi xác thực: hết phiên giữa lúc tải thì về trang đăng nhập
        handleAuthError(error);
        sua(id, { trangThai: "loi", cau: cauLoiTep(error) });
      } finally {
        huy.current.delete(id);
      }
    },
    [boNen, sua, taiLen, thuNho],
  );

  // Mỗi lần một tệp: có tệp đang tải thì chờ, hết thì lấy tệp chờ đầu tiên
  useEffect(() => {
    if (muc.some((m) => m.trangThai === "dang-tai")) return;
    const tiep = muc.find((m) => m.trangThai === "cho");
    if (tiep) void tai(tiep.id);
  }, [muc, tai]);

  // Rời trang thì hủy các lần tải đang chạy; tệp đã tải xong để job dọn lo
  useEffect(() => {
    const dangChay = huy.current;
    return () => {
      dangChay.forEach((dieuKhien) => dieuKhien.abort());
    };
  }, []);

  const them = useCallback(
    (danhSach: File[]) => {
      const lyDo: string[] = [];
      const moi: MucTep[] = [];
      let conCho = TEP_TOI_DA - mucRef.current.length;
      for (const tep of danhSach) {
        const loai = phanLoaiTep(tep);
        if (loai === null) {
          lyDo.push(CAU_TEP.SAI_LOAI);
        } else if (loai === "video" && tep.size > VIDEO_TOI_DA_BYTE) {
          lyDo.push(CAU_TEP.VIDEO_QUA_LON);
        } else if (conCho <= 0) {
          lyDo.push(CAU_TEP.QUA_NHIEU);
        } else {
          conCho--;
          const id = ++idTiep.current;
          goc.current.set(id, { tep });
          moi.push({
            id,
            loai,
            ten: loai === "anh" ? tenTepJpg(tep.name) : tep.name,
            dungLuongByte: tep.size,
            trangThai: "cho",
            phanTram: 0,
            noiDung: loai === "video" ? tep : undefined,
          });
        }
      }
      setThongBao(lyDo.length > 0 ? [...new Set(lyDo)].join(" ") : null);
      if (moi.length > 0) capNhat((truoc) => [...truoc, ...moi]);
    },
    [capNhat],
  );

  const bo = useCallback(
    (id: number) => {
      const m = mucRef.current.find((x) => x.id === id);
      if (!m) return;
      huy.current.get(id)?.abort();
      goc.current.delete(id);
      capNhat((truoc) => truoc.filter((x) => x.id !== id));
      if (m.maTep) boNen(m.maTep);
    },
    [boNen, capNhat],
  );

  const thuLai = useCallback(
    (id: number) => {
      const m = mucRef.current.find((x) => x.id === id);
      if (m?.trangThai === "loi") sua(id, { trangThai: "cho", cau: undefined });
    },
    [sua],
  );

  /** Bỏ các tệp đã tải ở những vị trí này (theo thứ tự `maTep`), không gọi bỏ tệp (server đã từ chối). */
  const boTheoChiSo = useCallback(
    (chiSo: number[]) => {
      const daTai = mucRef.current.filter((m) => m.maTep);
      const bo = new Set((chiSo.length > 0 ? chiSo : daTai.map((_, i) => i)).map((i) => daTai[i]?.id));
      capNhat((truoc) => truoc.filter((m) => !bo.has(m.id)));
    },
    [capNhat],
  );

  const maTep = muc.flatMap((m) => (m.trangThai === "da-tai" && m.maTep ? [m.maTep] : []));
  return {
    muc,
    maTep,
    dangTai: muc.some((m) => m.trangThai === "cho" || m.trangThai === "dang-tai"),
    coLoi: muc.some((m) => m.trangThai === "loi"),
    thongBao,
    them,
    bo,
    thuLai,
    boTheoChiSo,
  };
}

export type HangDoiTep = ReturnType<typeof useHangDoiTep>;
