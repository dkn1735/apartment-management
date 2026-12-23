import Link from "next/link";
import { dataTableColumns } from "@/components/data/data-table-columns";
import { StatusBadge } from "@/components/data/status-badge";
import { EMPTY_VALUE, formatNgayGio } from "@/lib/format";
import { hienToaCuTru, hienToaPhuTrach, TONE_TRANG_THAI, type TaiKhoanTomTat } from "@/lib/tai-khoan";
import { NHAN_VAI_TRO, type VaiTro } from "@/lib/vai-tro";

const col = dataTableColumns<TaiKhoanTomTat>();

const truocToa = [
  col.accessor("hoTen", {
    header: "Họ tên",
    // Chứa link vào chi tiết nên luôn hiện (spec 0046, AC-2)
    enableHiding: false,
    cell: (info) => (
      <span className="flex flex-col">
        <Link href={`/tai-khoan/${info.row.original.maNguoiDung}`}>{info.getValue()}</Link>
        <span className="text-xs text-muted-foreground">{info.row.original.maNguoiDung}</span>
      </span>
    ),
  }),
  col.accessor("soDienThoai", { header: "Số điện thoại" }),
  col.accessor("email", { header: "Email", cell: (info) => <span className="break-all">{info.getValue()}</span> }),
  col.display({
    id: "toaNha",
    header: "Tòa",
    cell: (info) => hienToaCuTru(info.row.original.toaNha, info.row.original.vaiTro.includes("CU_DAN")),
  }),
];

/** Cột chỉ Admin thấy, ngay sau cột Tòa (spec 0044, AC-10). */
const toaPhuTrach = col.display({
  id: "toaNhaPhuTrach",
  header: "Tòa phụ trách",
  cell: (info) => hienToaPhuTrach(info.row.original.toaNhaPhuTrach, info.row.original.chuaGanToa),
});

const sauToa = [
  col.accessor("vaiTro", {
    header: "Vai trò",
    cell: (info) =>
      info
        .getValue()
        .map((v) => NHAN_VAI_TRO[v as VaiTro])
        .join(", ") || EMPTY_VALUE,
  }),
  col.accessor("trangThaiTaiKhoan", {
    header: "Trạng thái",
    cell: (info) => (
      <span className="flex flex-wrap gap-1">
        <StatusBadge tone={TONE_TRANG_THAI[info.getValue()]}>{info.getValue()}</StatusBadge>
        {info.row.original.phaiDoiMatKhau && <StatusBadge tone="info">Chờ đổi mật khẩu</StatusBadge>}
      </span>
    ),
  }),
  col.accessor("dangNhapCuoiLuc", {
    header: "Đăng nhập gần nhất",
    cell: (info) => <span className="whitespace-nowrap">{formatNgayGio(info.getValue())}</span>,
  }),
];

const COT_ADMIN = col.columns([...truocToa, toaPhuTrach, ...sauToa]);
const COT_KHAC = col.columns([...truocToa, ...sauToa]);

/** Cột của bảng tài khoản; Admin có thêm cột Tòa phụ trách (spec 0044, AC-10). Mảng ổn định giữa các lần render. */
export function cotTaiKhoan(laAdmin: boolean) {
  return laAdmin ? COT_ADMIN : COT_KHAC;
}
