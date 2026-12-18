import {
  Building2,
  Calculator,
  ClipboardCheck,
  ClipboardPen,
  DoorOpen,
  FileCheck2,
  FilePlus2,
  Gauge,
  House,
  LifeBuoy,
  LayoutDashboard,
  MapPinned,
  Receipt,
  ReceiptText,
  Scale,
  ScrollText,
  ShieldBan,
  UserRound,
  UsersRound,
  Wallet,
  type LucideIcon,
} from "lucide-react";
import type { NavItem } from "@/components/layout/nav";
import type { VaiTro } from "@/lib/vai-tro";

type MucCoBan = { href: string; label: string; vaiTro: readonly VaiTro[] };

/** Mục đã bật: hiện ở menu và trang Tổng quan, nên phải có icon và mô tả. */
export type MucSanSang = MucCoBan & { sanSang: true; moTa: string; icon: LucideIcon };

/** Mục chưa bật: không hiện ở đâu, nhưng vẫn chặn trang nếu ai đó tạo trang mà quên bật cờ. */
export type MucChuaSanSang = MucCoBan & { sanSang: false };

export type MucChucNang = MucSanSang | MucChuaSanSang;

/** Hai mục cho mọi người đã đăng nhập; không thuộc ma trận chặn trang. */
export const MUC_CHUNG: readonly NavItem[] = [
  { href: "/", label: "Tổng quan", icon: LayoutDashboard },
  { href: "/ho-so", label: "Hồ sơ", icon: UserRound },
];

/**
 * Ma trận chức năng (spec 0006, mục Ma trận chức năng): nguồn duy nhất cho menu, trang Tổng quan và chặn trang.
 * Mỗi phân hệ sở hữu dòng của mình; khi làm phân hệ, thêm `icon`, `moTa` và bật `sanSang`.
 * Vai trò ở đây chỉ để tiện dụng, backend vẫn là nơi quyết định cuối cùng.
 */
export const MUC_CHUC_NANG: readonly MucChucNang[] = [
  {
    href: "/toa-nha",
    label: "Tòa nhà",
    vaiTro: ["BAN_QUAN_LY", "BAN_QUAN_TRI", "KE_TOAN", "KY_THUAT"],
    sanSang: true,
    moTa: "Danh mục tòa nhà, số tầng và số căn hộ",
    icon: Building2,
  },
  {
    href: "/can-ho",
    label: "Căn hộ",
    vaiTro: ["BAN_QUAN_LY", "BAN_QUAN_TRI", "KE_TOAN"],
    sanSang: true,
    moTa: "Tìm và quản lý căn hộ theo tòa, tầng, trạng thái",
    icon: DoorOpen,
  },
  {
    href: "/khu-vuc-chung",
    label: "Khu vực chung",
    vaiTro: ["BAN_QUAN_LY", "KY_THUAT"],
    sanSang: true,
    moTa: "Sảnh, hành lang, phòng kỹ thuật của từng tòa",
    icon: MapPinned,
  },
  {
    href: "/ho-so-cu-tru",
    label: "Hồ sơ cư trú",
    vaiTro: ["BAN_QUAN_LY"],
    sanSang: true,
    moTa: "Tra cứu hồ sơ cư trú toàn tòa và xử lý đề nghị chờ xác minh",
    icon: ClipboardCheck,
  },
  {
    href: "/can-ho-cua-toi",
    label: "Căn hộ của tôi",
    vaiTro: ["CU_DAN"],
    sanSang: true,
    moTa: "Thông tin căn hộ bạn đang cư trú",
    icon: House,
  },
  {
    href: "/chi-so",
    label: "Chỉ số điện nước",
    vaiTro: ["BAN_QUAN_LY", "KY_THUAT"],
    sanSang: true,
    moTa: "Danh mục đồng hồ điện, nước và tình trạng ghi chỉ số theo kỳ",
    icon: Gauge,
  },
  {
    href: "/chi-so/ghi",
    label: "Ghi chỉ số",
    vaiTro: ["KY_THUAT"],
    sanSang: true,
    moTa: "Ghi chỉ số điện, nước hằng tháng ngoài hiện trường",
    icon: ClipboardPen,
  },
  {
    href: "/chi-so/xac-minh",
    label: "Xác minh chỉ số",
    vaiTro: ["BAN_QUAN_LY"],
    sanSang: true,
    moTa: "Xử lý bản ghi chỉ số chờ xác minh ngoại lệ và đồng hồ báo lỗi",
    icon: FileCheck2,
  },
  {
    href: "/chi-so/tong-hop",
    label: "Tổng hợp chỉ số",
    vaiTro: ["KE_TOAN"],
    sanSang: true,
    moTa: "Tổng hợp lượng điện, nước của các căn hộ theo kỳ để lập phí",
    icon: Calculator,
  },
  {
    href: "/bieu-phi",
    label: "Biểu phí",
    vaiTro: ["BAN_QUAN_LY", "BAN_QUAN_TRI", "KE_TOAN", "CU_DAN"],
    sanSang: true,
    moTa: "Đơn giá phí quản lý, gửi xe, điện, nước đang và sắp áp dụng",
    icon: Receipt,
  },
  {
    href: "/bieu-phi/ban-hanh",
    label: "Ban hành biểu phí",
    vaiTro: ["KE_TOAN"],
    sanSang: true,
    moTa: "Ban hành giá mới cho một khoản phí từ một tháng",
    icon: FilePlus2,
  },
  {
    href: "/thong-bao-phi",
    label: "Thông báo phí",
    vaiTro: ["KE_TOAN", "BAN_QUAN_TRI"],
    sanSang: true,
    moTa: "Tra cứu thông báo phí và công nợ",
    icon: ReceiptText,
  },
  {
    href: "/thong-bao-phi/tinh-phi",
    label: "Tính phí kỳ",
    vaiTro: ["KE_TOAN"],
    sanSang: true,
    moTa: "Kiểm tra dữ liệu và tính thông báo phí của một kỳ",
    icon: Calculator,
  },
  {
    href: "/doi-soat",
    label: "Đối soát",
    vaiTro: ["KE_TOAN"],
    sanSang: true,
    moTa: "Thu tiền mặt tại quầy, chạy đối soát và gạch nợ công nợ",
    icon: Scale,
  },
  {
    href: "/phi-cua-toi",
    label: "Phí của tôi",
    vaiTro: ["CU_DAN"],
    sanSang: true,
    moTa: "Thông báo phí và dư nợ của căn hộ",
    icon: Wallet,
  },
  {
    href: "/phi-cua-toi/ket-qua-thanh-toan",
    label: "Kết quả thanh toán",
    vaiTro: ["CU_DAN"],
    sanSang: false,
  },
  {
    href: "/thanh-toan/gia-lap",
    label: "Cổng thanh toán giả lập",
    vaiTro: ["CU_DAN"],
    sanSang: false,
  },
  {
    href: "/bien-nhan",
    label: "Biên nhận thanh toán",
    vaiTro: ["CU_DAN", "KE_TOAN"],
    sanSang: false,
  },
  {
    href: "/yeu-cau-ho-tro",
    label: "Yêu cầu hỗ trợ",
    vaiTro: ["CU_DAN"],
    sanSang: true,
    moTa: "Gửi phiếu báo sự cố và theo dõi tiến độ xử lý",
    icon: LifeBuoy,
  },
  {
    href: "/phieu-ho-tro",
    label: "Chi tiết phiếu hỗ trợ",
    vaiTro: ["CU_DAN", "BAN_QUAN_LY", "KY_THUAT"],
    sanSang: false,
  },
  { href: "/dieu-phoi", label: "Điều phối sự cố", vaiTro: ["BAN_QUAN_LY"], sanSang: false },
  { href: "/cong-viec", label: "Công việc của tôi", vaiTro: ["KY_THUAT"], sanSang: false },
  { href: "/bao-tri", label: "Bảo trì", vaiTro: ["BAN_QUAN_LY"], sanSang: false },
  { href: "/thiet-bi", label: "Thiết bị kỹ thuật", vaiTro: ["BAN_QUAN_LY", "KY_THUAT"], sanSang: false },
  { href: "/tien-ich", label: "Tiện ích", vaiTro: ["BAN_QUAN_LY", "CU_DAN"], sanSang: false },
  { href: "/check-in", label: "Check in tiện ích", vaiTro: ["BAN_QUAN_LY", "BAO_VE"], sanSang: false },
  { href: "/thong-bao", label: "Thông báo", vaiTro: ["BAN_QUAN_LY", "CU_DAN"], sanSang: false },
  { href: "/khao-sat", label: "Khảo sát", vaiTro: ["BAN_QUAN_LY", "BAN_QUAN_TRI", "CU_DAN"], sanSang: false },
  { href: "/bao-cao", label: "Báo cáo", vaiTro: ["BAN_QUAN_LY", "BAN_QUAN_TRI", "KE_TOAN"], sanSang: false },
  {
    href: "/nhat-ky",
    label: "Nhật ký hệ thống",
    vaiTro: ["QUAN_TRI_VIEN", "BAN_QUAN_LY", "BAN_QUAN_TRI"],
    sanSang: true,
    moTa: "Lịch sử đăng nhập, đăng xuất và thao tác cần kiểm toán",
    icon: ScrollText,
  },
  {
    href: "/tai-khoan",
    label: "Tài khoản",
    vaiTro: ["QUAN_TRI_VIEN", "BAN_QUAN_LY"],
    sanSang: true,
    moTa: "Tạo, tìm, khóa tài khoản và đặt lại mật khẩu",
    icon: UsersRound,
  },
  {
    href: "/chan-ip",
    label: "IP bị chặn",
    vaiTro: ["QUAN_TRI_VIEN"],
    sanSang: true,
    moTa: "Xem IP bị chặn và IP sắp bị chặn đăng nhập hoặc quên mật khẩu, gỡ chặn hoặc xóa bộ đếm cho mạng chung tin cậy",
    icon: ShieldBan,
  },
];
