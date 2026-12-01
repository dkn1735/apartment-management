"use client";

import { useMutation } from "@tanstack/react-query";
import { useRef, useState } from "react";
import { CAU_LOI_ANH, LoiXuLyAnh, tenTepJpg } from "@/lib/anh";
import { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";

export type HamTaiAnh = (anh: Blob, tenTep: string) => Promise<{ maTep: string }>;
export type HamThuNho = (tep: File) => Promise<Blob>;

type AnhDaThuNho = { anh: Blob; tenTep: string };

export type TrangThaiTaiAnh =
  | { buoc: "nghi" }
  | { buoc: "dang-tai"; daThuNho?: AnhDaThuNho }
  | { buoc: "da-tai"; daThuNho: AnhDaThuNho; maTep: string }
  | { buoc: "loi"; daThuNho?: AnhDaThuNho; cau: string };

type UseTaiAnhOptions = {
  taiLen: HamTaiAnh;
  thuNho: HamThuNho;
  onChange: (maTep: string | null) => void;
  onDangTai?: (dangTai: boolean) => void;
};

/**
 * Thu nhỏ rồi tải ngay một ảnh (spec 0021, AC-12). Giá trị của ô chỉ đổi khi tải xong, nên tải lỗi
 * không làm mất ảnh đang có. Giữ lại ảnh đã thu nhỏ để "Thử lại" gửi đúng nội dung đó.
 */
export function useTaiAnh({ taiLen, thuNho, onChange, onDangTai }: UseTaiAnhOptions) {
  const [trangThai, setTrangThai] = useState<TrangThaiTaiAnh>({ buoc: "nghi" });
  // Chỉ kết quả của lần chọn mới nhất được dùng
  const lanMoiNhat = useRef(0);
  // Qua useMutation để lỗi hết phiên được xử lý chung (query-client)
  const { mutateAsync } = useMutation({ mutationFn: (gui: AnhDaThuNho) => taiLen(gui.anh, gui.tenTep) });

  function ketThucLoi(error: unknown, daThuNho?: AnhDaThuNho) {
    let cau: string = CAU_LOI_ANH.KHONG_DOC_DUOC;
    if (error instanceof ApiError) cau = messageFor(error);
    else if (error instanceof LoiXuLyAnh) cau = error.message;
    setTrangThai({ buoc: "loi", daThuNho, cau });
    onDangTai?.(false);
  }

  async function gui(lan: number, daThuNho: AnhDaThuNho) {
    setTrangThai({ buoc: "dang-tai", daThuNho });
    onDangTai?.(true);
    try {
      const { maTep } = await mutateAsync(daThuNho);
      if (lan !== lanMoiNhat.current) return;
      setTrangThai({ buoc: "da-tai", daThuNho, maTep });
      onChange(maTep);
      onDangTai?.(false);
    } catch (error) {
      if (lan === lanMoiNhat.current) ketThucLoi(error, daThuNho);
    }
  }

  async function chon(tep: File) {
    const lan = ++lanMoiNhat.current;
    setTrangThai({ buoc: "dang-tai" });
    onDangTai?.(true);
    let anh: Blob;
    try {
      anh = await thuNho(tep);
    } catch (error) {
      if (lan === lanMoiNhat.current) ketThucLoi(error);
      return;
    }
    if (lan === lanMoiNhat.current) await gui(lan, { anh, tenTep: tenTepJpg(tep.name) });
  }

  function thuLai() {
    if (trangThai.buoc === "loi" && trangThai.daThuNho) void gui(++lanMoiNhat.current, trangThai.daThuNho);
  }

  /** Đang lỗi thì chỉ bỏ lần chọn hỏng; còn lại thì gỡ ảnh khỏi ô. */
  function bo() {
    lanMoiNhat.current++;
    if (trangThai.buoc !== "loi") onChange(null);
    setTrangThai({ buoc: "nghi" });
    onDangTai?.(false);
  }

  return { trangThai, chon: (tep: File) => void chon(tep), thuLai, bo };
}
