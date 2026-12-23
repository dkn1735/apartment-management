"use client";

import { useMemo, useSyncExternalStore } from "react";
import type { RowData } from "@tanstack/react-table";
import type { DataTableColumn } from "./data-table-columns";

/** Khóa lưu cột đang ẩn, tách theo bảng và người dùng (spec 0046, AC-8). Chưa biết người dùng thì không có khóa. */
export function khoaCot(bang: string, maNguoiDung: string | undefined) {
  return maNguoiDung ? `chungcu:cot-an:${bang}:${maNguoiDung}` : undefined;
}

/** Giá trị chưa ghi được vào `localStorage`; được ưu tiên khi đọc (AC-10). */
const duPhong = new Map<string, string>();
/** Sự kiện `storage` chỉ bắn ở tab khác, nên tab hiện tại cần danh sách lắng nghe riêng. */
const nguoiNghe = new Set<() => void>();

function dangKy(baoDoi: () => void) {
  const tuTabKhac = (event: StorageEvent) => {
    // Giá trị mới từ tab kia thắng bản dự phòng
    if (event.key === null) duPhong.clear();
    else duPhong.delete(event.key);
    baoDoi();
  };
  nguoiNghe.add(baoDoi);
  window.addEventListener("storage", tuTabKhac);
  return () => {
    nguoiNghe.delete(baoDoi);
    window.removeEventListener("storage", tuTabKhac);
  };
}

/** `undefined` là trình duyệt chặn đọc. */
function docLuuTru(khoa: string): string | null | undefined {
  try {
    return window.localStorage.getItem(khoa);
  } catch {
    return undefined;
  }
}

function anhChup(khoa: string) {
  return duPhong.get(khoa) ?? docLuuTru(khoa) ?? null;
}

function phanTich(tho: string | null): string[] {
  if (!tho) return [];
  try {
    const giaTri: unknown = JSON.parse(tho);
    return Array.isArray(giaTri) ? giaTri.filter((ma): ma is string => typeof ma === "string") : [];
  } catch {
    return [];
  }
}

function luu(khoa: string, cotAn: string[], docDuoc: boolean) {
  const tho = JSON.stringify(cotAn);
  // Không đọc được thì không ghi, để khỏi đè mất lựa chọn đã lưu
  if (!docDuoc) duPhong.set(khoa, tho);
  else {
    try {
      if (cotAn.length === 0) window.localStorage.removeItem(khoa);
      else window.localStorage.setItem(khoa, tho);
      duPhong.delete(khoa);
    } catch {
      duPhong.set(khoa, tho);
    }
  }
  nguoiNghe.forEach((baoDoi) => baoDoi());
}

/** Danh sách mã cột đang ẩn, nhớ trong `localStorage` và đồng bộ giữa các tab (spec 0046, AC-7, AC-9, AC-10). */
export function useCotAn(khoa: string | undefined) {
  // Ảnh chụp là chuỗi thô: trả mảng mới mỗi lần sẽ vẽ lại vô hạn
  const tho = useSyncExternalStore(
    dangKy,
    () => (khoa ? anhChup(khoa) : null),
    () => null,
  );
  const cotAn = useMemo(() => phanTich(tho), [tho]);
  return {
    cotAn,
    datAn(id: string, an: boolean) {
      if (!khoa) return;
      // Đọc lại ngay lúc bấm để không đè thay đổi của tab khác; mã lạ được giữ nguyên
      const daLuu = docLuuTru(khoa);
      const khac = phanTich(duPhong.get(khoa) ?? daLuu ?? null).filter((ma) => ma !== id);
      luu(khoa, an ? [...khac, id] : khac, daLuu !== undefined);
    },
    hienTatCa() {
      if (khoa) luu(khoa, [], true);
    },
  };
}

/**
 * Trạng thái ẩn cột của một DataTable. Cột ẩn được là cột có `header` là chuỗi và không đặt `enableHiding: false`.
 * Không có `khoa` thì tính năng tắt.
 */
export function useChonCot<T extends RowData>(columns: DataTableColumn<T>[], khoa: string | undefined) {
  const { cotAn, datAn, hienTatCa } = useCotAn(khoa);
  // Lọc theo cột ẩn được, vì `getIsVisible()` của TanStack không xét `enableHiding` (AC-2)
  const cot = useMemo(
    () =>
      (khoa ? columns : []).flatMap((column) => {
        const id = column.id ?? ("accessorKey" in column ? String(column.accessorKey) : undefined);
        if (!id || column.enableHiding === false || typeof column.header !== "string") return [];
        return [{ id, nhan: column.header, hien: !cotAn.includes(id) }];
      }),
    [columns, khoa, cotAn],
  );
  const columnVisibility = useMemo(
    () => Object.fromEntries(cot.filter((c) => !c.hien).map((c) => [c.id, false])),
    [cot],
  );
  return { cot, columnVisibility, datAn, hienTatCa };
}
