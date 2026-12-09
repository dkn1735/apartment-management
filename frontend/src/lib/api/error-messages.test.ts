import { describe, expect, it } from "vitest";
import { ApiError } from "./api";
import { messageFor, requestIdToShow, thongBaoChanIp, thongBaoChanIpDatLai, thongBaoKhoaTam } from "./error-messages";

const error = (status: number, errorCode: string, requestId?: string) =>
  new ApiError({ status, errorCode, message: "raw", requestId });

describe("messageFor", () => {
  it("dùng câu trong từ điển theo errorCode", () => {
    expect(messageFor(error(409, "CONFLICT"))).toBe(
      "Dữ liệu bị trùng hoặc đang ở trạng thái không cho phép thao tác này.",
    );
  });

  it("mã chưa có thì dùng câu chung theo mã HTTP", () => {
    expect(messageFor(error(422, "XYZ"))).toBe("Dữ liệu chưa hợp lệ, vui lòng kiểm tra lại.");
    expect(messageFor(error(503, "XYZ"))).toBe("Hệ thống đang gặp sự cố, vui lòng thử lại sau.");
    expect(messageFor(error(0, "toString"))).toBe("Hệ thống đang gặp sự cố, vui lòng thử lại sau.");
  });
});

describe("requestIdToShow", () => {
  it("hiện mã cho 5xx và BACKEND_UNAVAILABLE, không cho 4xx", () => {
    expect(requestIdToShow(error(500, "INTERNAL_ERROR", "abc"))).toBe("abc");
    expect(requestIdToShow(error(0, "BACKEND_UNAVAILABLE", "abc"))).toBe("abc");
    expect(requestIdToShow(error(409, "CONFLICT", "abc"))).toBeUndefined();
    expect(requestIdToShow(error(500, "INTERNAL_ERROR"))).toBeUndefined();
  });
});

describe("thông báo khóa tạm (spec 0009, AC-13)", () => {
  it.each([
    [720, "Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau 12 phút hoặc liên hệ ban quản lý."],
    [721, "Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau 13 phút hoặc liên hệ ban quản lý."],
    [1, "Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau 1 phút hoặc liên hệ ban quản lý."],
    [undefined, "Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau ít phút hoặc liên hệ ban quản lý."],
  ])("retryAfter %s", (retryAfter, text) => {
    expect(thongBaoKhoaTam(retryAfter)).toBe(text);
    expect(
      messageFor(new ApiError({ status: 429, errorCode: "AUTH_TOO_MANY_ATTEMPTS", message: "x", retryAfter })),
    ).toBe(text);
  });
});

describe("thông báo chặn đăng nhập theo IP (spec 0030, AC-16)", () => {
  it.each([
    [900, "Có quá nhiều lần đăng nhập sai từ mạng của bạn. Vui lòng thử lại sau 15 phút."],
    [721, "Có quá nhiều lần đăng nhập sai từ mạng của bạn. Vui lòng thử lại sau 13 phút."],
    [1, "Có quá nhiều lần đăng nhập sai từ mạng của bạn. Vui lòng thử lại sau 1 phút."],
    [0, "Có quá nhiều lần đăng nhập sai từ mạng của bạn. Vui lòng thử lại sau ít phút."],
    [undefined, "Có quá nhiều lần đăng nhập sai từ mạng của bạn. Vui lòng thử lại sau ít phút."],
  ])("retryAfter %s", (retryAfter, text) => {
    expect(thongBaoChanIp(retryAfter)).toBe(text);
    expect(messageFor(new ApiError({ status: 429, errorCode: "AUTH_IP_RATE_LIMITED", message: "x", retryAfter }))).toBe(
      text,
    );
  });
});

describe("thông báo chặn yêu cầu quên mật khẩu theo IP (spec 0031, AC-13)", () => {
  it.each([
    [3600, "Có quá nhiều yêu cầu đặt lại mật khẩu từ mạng của bạn. Vui lòng thử lại sau 60 phút."],
    [61, "Có quá nhiều yêu cầu đặt lại mật khẩu từ mạng của bạn. Vui lòng thử lại sau 2 phút."],
    [1, "Có quá nhiều yêu cầu đặt lại mật khẩu từ mạng của bạn. Vui lòng thử lại sau 1 phút."],
    [0, "Có quá nhiều yêu cầu đặt lại mật khẩu từ mạng của bạn. Vui lòng thử lại sau ít phút."],
    [undefined, "Có quá nhiều yêu cầu đặt lại mật khẩu từ mạng của bạn. Vui lòng thử lại sau ít phút."],
  ])("retryAfter %s", (retryAfter, text) => {
    expect(thongBaoChanIpDatLai(retryAfter)).toBe(text);
    expect(
      messageFor(new ApiError({ status: 429, errorCode: "AUTH_RESET_IP_RATE_LIMITED", message: "x", retryAfter })),
    ).toBe(text);
  });
});

describe("mã lỗi căn hộ và hồ sơ cư trú (spec 0014, 0015)", () => {
  // covers: AC-6, AC-8, AC-10, AC-17 (spec 0014); AC-3, AC-4, AC-5, AC-6, AC-7, AC-17 (spec 0015)
  it.each([
    [422, "CANHO_TRANG_THAI_MAU_THUAN_CU_TRU", "Trạng thái sử dụng không khớp với hồ sơ cư trú hiện tại."],
    [
      422,
      "CUTRU_TAI_KHOAN_NGUNG_HOAT_DONG",
      "Tài khoản cư dân đã ngừng hoạt động, không thể ghi nhận hoặc duyệt hồ sơ cư trú.",
    ],
    [409, "CUTRU_TRUNG_KHOANG_NGAY_CU_DAN", "Cư dân đã có hồ sơ cư trú hợp lệ giao khoảng ngày tại căn hộ này."],
    [409, "CUTRU_DA_CO_CHU_CAN_HO", "Căn hộ đã có chủ căn hộ hợp lệ trong khoảng ngày này."],
    [409, "CUTRU_HO_SO_DA_HET_HIEU_LUC", "Hồ sơ cư trú đã hết hiệu lực, không thể chỉnh sửa."],
    [409, "CUTRU_HO_SO_DANG_CHO_XAC_MINH", "Hồ sơ đang chờ xác minh, chưa thể chỉnh sửa tại đây."],
    [409, "CUTRU_DE_NGHI_DA_KET_THUC", "Đề nghị cư trú đã kết thúc xử lý, không thể chỉnh sửa."],
    [
      422,
      "CUTRU_KHONG_KHOP_CU_DAN",
      "Không tìm thấy tài khoản cư dân khớp đồng thời số CCCD và số điện thoại đã nhập.",
    ],
    [409, "CUTRU_DA_CO_DE_NGHI_CHO_XAC_MINH", "Cư dân này đã có đề nghị cư trú đang chờ xác minh tại căn hộ."],
    [
      422,
      "CUTRU_VUOT_SO_DE_NGHI_CHO_XAC_MINH",
      "Căn hộ đang có tối đa 10 đề nghị chờ xác minh, vui lòng chờ Ban quản lý xử lý hoặc hủy đề nghị cũ.",
    ],
    [409, "CUTRU_DE_NGHI_KHONG_CON_CHO_XAC_MINH", "Đề nghị cư trú không còn ở trạng thái chờ xác minh."],
    [
      422,
      "CUTRU_DE_NGHI_DA_QUA_NGAY_KET_THUC",
      "Đề nghị cư trú đã qua ngày kết thúc, vui lòng từ chối để cư dân gửi lại.",
    ],
  ])("ánh xạ %s %s sang đúng thông báo tiếng Việt thay vì message thô", (status, errorCode, expected) => {
    expect(messageFor(error(status, errorCode))).toBe(expected);
  });
});

// spec 0016, AC-16
describe("mã lỗi phương tiện", () => {
  it.each([
    [422, "PHUONGTIEN_CHU_XE_KHONG_CU_TRU"],
    [422, "PHUONGTIEN_TAI_KHOAN_NGUNG_HOAT_DONG"],
    [422, "PHUONGTIEN_VUOT_SO_DON_CHO_DUYET"],
    [409, "PHUONGTIEN_TRUNG_BIEN_SO"],
    [409, "PHUONGTIEN_CHUYEN_TRANG_THAI_KHONG_HOP_LE"],
    [409, "PHUONGTIEN_DON_KHONG_CON_CHO_DUYET"],
  ])("%s %s có câu riêng, không rơi về câu chung", (status, ma) => {
    expect(messageFor(error(status, ma))).not.toBe(messageFor(error(status, "XYZ")));
  });
});

// spec 0019, AC-17
describe("mã lỗi đồng hồ lỗi và xác minh ngoại lệ", () => {
  it.each([
    [409, "CHISO_DA_XAC_MINH"],
    [422, "CHISO_CAN_GHI_CHU"],
    [409, "CHISO_KHONG_CHO_XAC_MINH"],
    [422, "CHISO_CON_BAN_GHI_CU_HON"],
    [422, "CHISO_THIEU_CHI_SO"],
    [422, "CHISO_DAU_VAO_XAC_MINH"],
    [422, "CHISO_VUOT_CHI_SO_CUOI"],
    [422, "CHISO_TINH_LAI_AM"],
  ])("%s %s có câu riêng, không rơi về câu chung", (status, ma) => {
    expect(messageFor(error(status, ma))).not.toBe(messageFor(error(status, "XYZ")));
  });
});

// spec 0023, AC-15
describe("mã lỗi biểu phí dịch vụ", () => {
  it.each([
    [422, "BIEUPHI_THANG_DA_QUA"],
    [409, "BIEUPHI_TRUNG_THANG"],
    [409, "BIEUPHI_DA_HUY"],
    [409, "BIEUPHI_DA_KHOA"],
  ])("%s %s có câu riêng, không rơi về câu chung", (status, ma) => {
    expect(messageFor(error(status, ma))).not.toBe(messageFor(error(status, "XYZ")));
  });
});

// spec 0024, AC-24
describe("mã lỗi tính thông báo phí và khóa chỉ số", () => {
  it.each([
    [422, "THONGBAOPHI_KY_CHUA_KET_THUC", "Chỉ tính phí cho kỳ đã kết thúc (trước 12/2026)"],
    [422, "THONGBAOPHI_THIEU_BIEU_PHI", "Chưa có biểu phí kỳ 11/2026 cho: Phí quản lý, Điện sinh hoạt"],
    [
      409,
      "CHISO_DA_TINH_PHI",
      "Số liệu của đồng hồ này đã được dùng để lập thông báo phí, không thể duyệt làm thay đổi lượng tiêu thụ",
    ],
    [
      422,
      "CHISO_KY_DA_TINH_PHI",
      "Kỳ 11/2026 của căn này đã lập thông báo phí. Vui lòng chọn ngày ngừng trong tháng hiện tại hoặc một kỳ chưa tính phí.",
    ],
  ])("%s %s ưu tiên message của server khi có", (status, errorCode, serverMsg) => {
    expect(messageFor(new ApiError({ status, errorCode, message: serverMsg }))).toBe(serverMsg);
  });

  it.each([
    [422, "THONGBAOPHI_KY_CHUA_KET_THUC"],
    [422, "THONGBAOPHI_THIEU_BIEU_PHI"],
    [409, "CHISO_DA_TINH_PHI"],
    [422, "CHISO_KY_DA_TINH_PHI"],
  ])("%s %s dùng câu dự phòng trong từ điển khi message rỗng", (status, errorCode) => {
    const fallback = messageFor(new ApiError({ status, errorCode, message: "   " }));
    expect(fallback).not.toBe(messageFor(error(status, "XYZ")));
    expect(fallback.length).toBeGreaterThan(0);
  });
});

// spec 0026, AC-23
describe("mã lỗi phát hành và gửi lại thông báo phí", () => {
  it.each([
    [
      422,
      "THONGBAOPHI_HAN_DA_QUA",
      "Có 3 thông báo đã quá hạn thanh toán (sớm nhất 01/11/2026). Vui lòng chọn hạn thanh toán mới cho cả lô.",
    ],
    [422, "THONGBAOPHI_CHUA_PHAT_HANH", "Thông báo phí chưa phát hành"],
    [409, "THONGBAOPHI_DANG_GUI", "Thông báo phí đang được gửi, vui lòng chờ gửi xong rồi thử lại"],
    [422, "THONGBAOPHI_KHONG_NGUOI_NHAN", "Căn hộ không có cư dân nào có tài khoản đang hoạt động để nhận thông báo"],
  ])("%s %s ưu tiên message của server khi có", (status, errorCode, serverMsg) => {
    expect(messageFor(new ApiError({ status, errorCode, message: serverMsg }))).toBe(serverMsg);
  });

  it.each([
    [422, "THONGBAOPHI_HAN_DA_QUA"],
    [422, "THONGBAOPHI_CHUA_PHAT_HANH"],
    [409, "THONGBAOPHI_DANG_GUI"],
    [422, "THONGBAOPHI_KHONG_NGUOI_NHAN"],
  ])("%s %s dùng câu dự phòng trong từ điển khi message rỗng", (status, errorCode) => {
    const fallback = messageFor(new ApiError({ status, errorCode, message: "   " }));
    expect(fallback).not.toBe(messageFor(error(status, "XYZ")));
    expect(fallback.length).toBeGreaterThan(0);
  });
});

// spec 0027, AC-24
describe("mã lỗi thu tiền mặt, đối soát và gạch nợ", () => {
  it.each([
    [422, "THANHTOAN_KHAC_CAN_HO"],
    [422, "THANHTOAN_CHUA_PHAT_HANH"],
    [422, "THANHTOAN_NGUOI_NOP_KHONG_O_CAN"],
    [422, "THANHTOAN_VUOT_DU_NO"],
    [409, "THANHTOAN_KHOA_TRUNG"],
    [409, "THANHTOAN_DA_XU_LY"],
    [422, "THANHTOAN_CHUA_DOI_SOAT"],
    [409, "THANHTOAN_KET_QUA_DA_DOI"],
    [422, "THANHTOAN_KHONG_TIM_THAY_HOA_DON"],
    [422, "THANHTOAN_KHONG_PHAI_TIEN_MAT"],
  ])("%s %s có câu tiếng Việt riêng trong từ điển", (status, ma) => {
    expect(messageFor(error(status, ma))).not.toBe(messageFor(error(status, "XYZ")));
  });
});
