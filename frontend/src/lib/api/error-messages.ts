import type { ApiError } from "./api";

/**
 * Từ điển errorCode sang câu tiếng Việt (spec 0003, mục Xử lý lỗi API).
 * Mã riêng của phân hệ (AUTH_...) được tính năng sở hữu nó thêm vào đây.
 */
export const ERROR_MESSAGES: Readonly<Record<string, string>> = {
  VALIDATION_FAILED: "Dữ liệu chưa hợp lệ, vui lòng kiểm tra các ô được đánh dấu.",
  MALFORMED_REQUEST: "Yêu cầu không hợp lệ, vui lòng tải lại trang và thử lại.",
  METHOD_NOT_ALLOWED: "Thao tác này không được hỗ trợ.",
  UNSUPPORTED_MEDIA_TYPE: "Định dạng dữ liệu gửi lên không được hỗ trợ.",
  UNAUTHENTICATED: "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.",
  FORBIDDEN: "Bạn không có quyền thực hiện thao tác này.",
  NOT_FOUND: "Không tìm thấy dữ liệu yêu cầu, có thể nó đã bị xóa.",
  CONFLICT: "Dữ liệu bị trùng hoặc đang ở trạng thái không cho phép thao tác này.",
  CONCURRENT_MODIFICATION: "Dữ liệu vừa được người khác thay đổi, vui lòng tải lại và thử lại.",
  PAYLOAD_TOO_LARGE: "Tệp quá lớn so với giới hạn cho phép.",
  BUSINESS_RULE_VIOLATION: "Thao tác vi phạm quy định của hệ thống.",
  INTERNAL_ERROR: "Hệ thống đang gặp sự cố, vui lòng thử lại sau.",
  BACKEND_UNAVAILABLE: "Không kết nối được tới máy chủ, vui lòng thử lại sau ít phút.",
  CSRF_REJECTED: "Yêu cầu bị từ chối vì lý do bảo mật. Vui lòng tải lại trang và thử lại.",
  // Phân hệ xác thực (spec 0004); backend dùng cùng các câu này làm message
  AUTH_INVALID_CREDENTIALS: "Số điện thoại, email hoặc mật khẩu không đúng.",
  AUTH_ACCOUNT_LOCKED: "Tài khoản đang bị khóa hoặc đã ngừng hoạt động. Vui lòng liên hệ ban quản lý.",
  // Spec 0005: mọi lý do làm mới thất bại dùng chung câu này
  AUTH_REFRESH_INVALID: "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.",
  // API-AUTH-04: đổi mật khẩu
  AUTH_OLD_PASSWORD_INCORRECT: "Mật khẩu hiện tại không đúng.",
  // Spec 0008: quản lý tài khoản
  AUTH_IDENTITY_TAKEN: "Thông tin đã được dùng cho tài khoản khác.",
  AUTH_ROLE_IN_USE:
    "Vai trò này đang gắn với dữ liệu khác nên không gỡ được. Nếu người này không còn làm việc, hãy chuyển tài khoản sang Ngừng hoạt động.",
  AUTH_LAST_ROLE:
    "Tài khoản phải có ít nhất một vai trò. Nếu người này không còn dùng hệ thống, hãy chuyển sang Ngừng hoạt động.",
  AUTH_SELF_PROTECTED: "Bạn không thể tự gỡ vai trò quản trị, tự khóa hay tự đặt lại mật khẩu của mình.",
  AUTH_LAST_ADMIN: "Hệ thống phải luôn còn ít nhất một quản trị viên đang hoạt động.",
  AUTH_PASSWORD_CHANGE_REQUIRED: "Bạn cần đổi mật khẩu tạm trước khi tiếp tục.",
  // Spec 0009: khóa tạm đăng nhập; có Retry-After thì dùng thongBaoKhoaTam để nêu số phút
  AUTH_TOO_MANY_ATTEMPTS: "Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau ít phút hoặc liên hệ ban quản lý.",
  // Spec 0030: chặn đăng nhập theo IP; có Retry-After thì dùng thongBaoChanIp để nêu số phút
  AUTH_IP_RATE_LIMITED: "Có quá nhiều lần đăng nhập sai từ mạng của bạn. Vui lòng thử lại sau ít phút.",
  // Spec 0031: chặn yêu cầu quên mật khẩu theo IP; có Retry-After thì dùng thongBaoChanIpDatLai để nêu số phút
  AUTH_RESET_IP_RATE_LIMITED: "Có quá nhiều yêu cầu đặt lại mật khẩu từ mạng của bạn. Vui lòng thử lại sau ít phút.",
  // Spec 0010: mọi lý do link đặt lại mật khẩu không dùng được dùng chung câu này
  AUTH_RESET_TOKEN_INVALID: "Link đặt lại mật khẩu không hợp lệ hoặc đã hết hạn. Vui lòng yêu cầu link mới.",
  // Spec 0022: gán nhân viên vào tòa nhà
  AUTH_ROLE_NOT_BUILDING_SCOPED: "Chỉ gán tòa cho tài khoản có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ.",
  // Spec 0011, 0012, 0013, 0014: tòa nhà, tầng và căn hộ
  CANHO_TOA_NHA_DA_TON_TAI: "Tòa nhà đã tồn tại.",
  CANHO_TANG_SAI_THU_TU: "Tầng mới phải nối tiếp tầng cao nhất của tòa.",
  CANHO_CAN_HO_DA_TON_TAI: "Căn hộ đã tồn tại.",
  CANHO_TIEN_ICH_KHONG_DOI: "Trạng thái tiện ích của căn hộ đã thay đổi, vui lòng tải lại.",
  CANHO_TRANG_THAI_MAU_THUAN_CU_TRU: "Trạng thái sử dụng không khớp với hồ sơ cư trú hiện tại.",
  // Spec 0014, 0015: hồ sơ cư trú căn hộ và đề nghị cư trú
  CUTRU_TAI_KHOAN_NGUNG_HOAT_DONG: "Tài khoản cư dân đã ngừng hoạt động, không thể ghi nhận hoặc duyệt hồ sơ cư trú.",
  CUTRU_TRUNG_KHOANG_NGAY_CU_DAN: "Cư dân đã có hồ sơ cư trú hợp lệ giao khoảng ngày tại căn hộ này.",
  CUTRU_DA_CO_CHU_CAN_HO: "Căn hộ đã có chủ căn hộ hợp lệ trong khoảng ngày này.",
  CUTRU_HO_SO_DA_HET_HIEU_LUC: "Hồ sơ cư trú đã hết hiệu lực, không thể chỉnh sửa.",
  CUTRU_HO_SO_DANG_CHO_XAC_MINH: "Hồ sơ đang chờ xác minh, chưa thể chỉnh sửa tại đây.",
  CUTRU_DE_NGHI_DA_KET_THUC: "Đề nghị cư trú đã kết thúc xử lý, không thể chỉnh sửa.",
  CUTRU_KHONG_KHOP_CU_DAN: "Không tìm thấy tài khoản cư dân khớp đồng thời số CCCD và số điện thoại đã nhập.",
  CUTRU_DA_CO_DE_NGHI_CHO_XAC_MINH: "Cư dân này đã có đề nghị cư trú đang chờ xác minh tại căn hộ.",
  CUTRU_VUOT_SO_DE_NGHI_CHO_XAC_MINH:
    "Căn hộ đang có tối đa 10 đề nghị chờ xác minh, vui lòng chờ Ban quản lý xử lý hoặc hủy đề nghị cũ.",
  CUTRU_DE_NGHI_KHONG_CON_CHO_XAC_MINH: "Đề nghị cư trú không còn ở trạng thái chờ xác minh.",
  CUTRU_DE_NGHI_DA_QUA_NGAY_KET_THUC: "Đề nghị cư trú đã qua ngày kết thúc, vui lòng từ chối để cư dân gửi lại.",
  // Spec 0016: phương tiện gửi xe căn hộ
  PHUONGTIEN_CHU_XE_KHONG_CU_TRU: "Chủ xe không đang cư trú hợp lệ tại căn hộ này.",
  PHUONGTIEN_TAI_KHOAN_NGUNG_HOAT_DONG:
    "Tài khoản của chủ xe đã ngừng hoạt động, không thể đăng ký hoặc kích hoạt phương tiện.",
  PHUONGTIEN_VUOT_SO_DON_CHO_DUYET:
    "Căn hộ đang có tối đa 10 đơn đăng ký xe chờ duyệt, vui lòng chờ Ban quản lý xử lý hoặc rút đơn cũ.",
  PHUONGTIEN_TRUNG_BIEN_SO: "Biển số này đang được đăng ký cho một phương tiện khác.",
  PHUONGTIEN_CHUYEN_TRANG_THAI_KHONG_HOP_LE:
    "Không thể chuyển phương tiện từ trạng thái hiện tại sang trạng thái đã chọn.",
  PHUONGTIEN_DON_KHONG_CON_CHO_DUYET: "Đơn đăng ký phương tiện không còn ở trạng thái chờ duyệt.",
  // Spec 0017: danh mục và quản lý đồng hồ
  CHISO_CAN_DA_CO_DONG_HO: "Căn hộ đã có đồng hồ loại này đang hoạt động.",
  CHISO_TRUNG_SO_SERI: "Số seri đã được dùng cho đồng hồ khác.",
  CHISO_DONG_HO_DA_NGUNG: "Đồng hồ đã ngừng sử dụng.",
  CHISO_DA_CO_BAN_GHI: "Đồng hồ đã có bản ghi chỉ số, không sửa được chỉ số ban đầu và ngày lắp đặt.",
  CHISO_NGAY_KHONG_HOP_LE: "Ngày đã chọn không hợp lệ với lịch sử đồng hồ.",
  CHISO_CHI_SO_CUOI_NHO_HON: "Chỉ số cuối không được nhỏ hơn chỉ số gần nhất.",
  // Spec 0018: ghi và sửa chỉ số hằng tháng
  CHISO_SAI_KY: "Kỳ ghi chỉ số đã chuyển sang tháng mới. Vui lòng tải lại trang để ghi kỳ hiện tại.",
  CHISO_DA_GHI_KY_NAY: "Đồng hồ này đã được ghi chỉ số trong kỳ hiện tại.",
  CHISO_CHI_SO_GIAM: "Chỉ số mới nhỏ hơn chỉ số kỳ trước. Vui lòng kiểm tra lại, xác nhận và ghi chú lý do.",
  CHISO_TANG_BAT_THUONG:
    "Lượng tiêu thụ tăng cao bất thường so với mức trung bình. Vui lòng kiểm tra lại, xác nhận và ghi chú lý do.",
  CHISO_HET_KY_SUA: "Chỉ sửa được bản ghi chỉ số của kỳ hiện tại.",
  // Spec 0019: đồng hồ lỗi và xác minh ngoại lệ
  CHISO_DA_XAC_MINH: "Bản ghi đã được BQL xác minh, không sửa được.",
  CHISO_CAN_GHI_CHU: "Vui lòng ghi chú lý do bất thường.",
  CHISO_KHONG_CHO_XAC_MINH: "Bản ghi này không còn chờ xác minh.",
  CHISO_CON_BAN_GHI_CU_HON: "Còn bản ghi chờ xác minh của kỳ cũ hơn. Vui lòng xử lý kỳ đó trước.",
  CHISO_THIEU_CHI_SO: "Bản ghi không có chỉ số, chỉ từ chối được.",
  CHISO_DAU_VAO_XAC_MINH: "Thông tin xác minh chưa thỏa điều kiện của loại ngoại lệ đã chọn.",
  CHISO_VUOT_CHI_SO_CUOI: "Chỉ số đang duyệt lớn hơn chỉ số cuối lúc ngừng đồng hồ.",
  CHISO_TINH_LAI_AM: "Chỉ số đang duyệt lớn hơn chỉ số của kỳ sau đã ghi nhận. Vui lòng xem lại trước khi duyệt.",
  // Spec 0021: ảnh minh chứng và kho tệp dùng chung; backend dùng cùng các câu này làm message
  CHISO_CAN_ANH_MINH_CHUNG: "Bản ghi cần xác minh phải có ảnh chụp đồng hồ.",
  TEP_LOAI_KHONG_HO_TRO: "Chỉ nhận ảnh JPEG, PNG hoặc WebP.",
  TEP_KHONG_GAN_DUOC: "Ảnh đã hết hạn hoặc không dùng được, vui lòng tải lại ảnh.",
  TEP_QUA_NHIEU_CHUA_GAN: "Bạn đã tải quá nhiều tệp chưa gửi kèm phiếu. Hãy bỏ bớt tệp, gửi phiếu hoặc thử lại sau.",
  // Spec 0023: biểu phí dịch vụ
  BIEUPHI_THANG_DA_QUA: "Tháng hiệu lực phải từ tháng hiện tại trở đi.",
  BIEUPHI_TRUNG_THANG: "Khoản phí này đã có biểu phí bắt đầu từ tháng đã chọn. Hãy hủy bản đó trước nếu muốn thay.",
  BIEUPHI_DA_HUY: "Biểu phí này đã bị hủy trước đó.",
  BIEUPHI_DA_KHOA: "Biểu phí đã áp dụng cho tháng đã qua nên không thể hủy.",
  // Spec 0024: tính thông báo phí kỳ và khóa chỉ số sau tính phí
  THONGBAOPHI_KY_CHUA_KET_THUC: "Chỉ tính phí cho kỳ đã kết thúc.",
  THONGBAOPHI_THIEU_BIEU_PHI: "Chưa có đủ biểu phí cho kỳ đã chọn.",
  CHISO_DA_TINH_PHI:
    "Số liệu của đồng hồ này đã được dùng để lập thông báo phí, không thể duyệt làm thay đổi lượng tiêu thụ.",
  CHISO_KY_DA_TINH_PHI:
    "Kỳ của ngày đã chọn đã lập thông báo phí. Vui lòng chọn ngày trong tháng hiện tại hoặc một kỳ chưa tính phí.",
  // Spec 0026: phát hành thông báo phí hàng loạt
  THONGBAOPHI_HAN_DA_QUA: "Có thông báo đã quá hạn thanh toán. Vui lòng chọn hạn thanh toán mới cho cả lô.",
  THONGBAOPHI_CHUA_PHAT_HANH: "Thông báo phí chưa phát hành.",
  THONGBAOPHI_DANG_GUI: "Thông báo phí đang được gửi, vui lòng chờ gửi xong rồi thử lại.",
  THONGBAOPHI_KHONG_NGUOI_NHAN: "Căn hộ không có cư dân nào có tài khoản đang hoạt động để nhận thông báo.",
  // Spec 0027: thu tiền mặt, đối soát và gạch nợ
  THANHTOAN_KHAC_CAN_HO: "Thông báo phí không thuộc căn hộ đã chọn.",
  THANHTOAN_CHUA_PHAT_HANH: "Thông báo phí chưa phát hành hoặc không có khoản phải thu.",
  THANHTOAN_NGUOI_NOP_KHONG_O_CAN: "Người nộp không đang cư trú tại căn hộ.",
  THANHTOAN_VUOT_DU_NO: "Số tiền vượt quá dư nợ còn có thể thu.",
  THANHTOAN_KHOA_TRUNG: "Khóa yêu cầu này đã được dùng cho phiếu thu có nội dung khác.",
  THANHTOAN_DA_XU_LY: "Giao dịch đã được xử lý.",
  THANHTOAN_CHUA_DOI_SOAT: "Giao dịch chưa được đối soát.",
  THANHTOAN_KET_QUA_DA_DOI: "Kết quả đối soát đã thay đổi, hãy chạy đối soát lại.",
  THANHTOAN_KHONG_TIM_THAY_HOA_DON: "Giao dịch không gắn được với thông báo phí nào đang thu được.",
  THANHTOAN_KHONG_PHAI_TIEN_MAT: "Chỉ hủy được giao dịch tiền mặt hoặc cổng thanh toán.",
  // Spec 0028: thanh toán trực tuyến
  THANHTOAN_KHONG_CON_NO: "Kỳ phí này không còn khoản nào cần thanh toán.",
};

const MA_LOI_DUNG_MESSAGE_SERVER = new Set([
  "THONGBAOPHI_KY_CHUA_KET_THUC",
  "THONGBAOPHI_THIEU_BIEU_PHI",
  "CHISO_DA_TINH_PHI",
  "CHISO_KY_DA_TINH_PHI",
  "THONGBAOPHI_HAN_DA_QUA",
  "THONGBAOPHI_CHUA_PHAT_HANH",
  "THONGBAOPHI_DANG_GUI",
  "THONGBAOPHI_KHONG_NGUOI_NHAN",
]);

/** Câu khi bị khóa tạm, có số phút làm tròn lên từ `Retry-After` (spec 0009, AC-13); thiếu thì câu mặc định. */
export function thongBaoKhoaTam(retryAfter: number | undefined): string {
  if (retryAfter === undefined || !Number.isFinite(retryAfter) || retryAfter <= 0) {
    return ERROR_MESSAGES.AUTH_TOO_MANY_ATTEMPTS;
  }
  const phut = Math.max(1, Math.ceil(retryAfter / 60));
  return `Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau ${phut} phút hoặc liên hệ ban quản lý.`;
}

/** Câu khi bị chặn đăng nhập theo IP, có số phút làm tròn lên từ `Retry-After` (spec 0030, AC-16); thiếu thì câu mặc định. */
export function thongBaoChanIp(retryAfter: number | undefined): string {
  if (retryAfter === undefined || !Number.isFinite(retryAfter) || retryAfter <= 0) {
    return ERROR_MESSAGES.AUTH_IP_RATE_LIMITED;
  }
  const phut = Math.max(1, Math.ceil(retryAfter / 60));
  return `Có quá nhiều lần đăng nhập sai từ mạng của bạn. Vui lòng thử lại sau ${phut} phút.`;
}

/** Câu khi bị chặn yêu cầu đặt lại mật khẩu theo IP, có số phút làm tròn lên từ `Retry-After` (spec 0031, AC-13); thiếu thì câu mặc định. */
export function thongBaoChanIpDatLai(retryAfter: number | undefined): string {
  if (retryAfter === undefined || !Number.isFinite(retryAfter) || retryAfter <= 0) {
    return ERROR_MESSAGES.AUTH_RESET_IP_RATE_LIMITED;
  }
  const phut = Math.max(1, Math.ceil(retryAfter / 60));
  return `Có quá nhiều yêu cầu đặt lại mật khẩu từ mạng của bạn. Vui lòng thử lại sau ${phut} phút.`;
}

/** Câu chung theo mã HTTP khi errorCode chưa có trong từ điển. */
function messageForStatus(status: number): string {
  switch (status) {
    case 400:
    case 422:
      return "Dữ liệu chưa hợp lệ, vui lòng kiểm tra lại.";
    case 401:
      return "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.";
    case 403:
      return "Bạn không có quyền thực hiện thao tác này.";
    case 404:
      return "Không tìm thấy dữ liệu yêu cầu.";
    case 409:
      return "Dữ liệu đã thay đổi hoặc bị trùng, vui lòng tải lại và thử lại.";
    case 413:
      return "Tệp quá lớn.";
    default:
      return "Hệ thống đang gặp sự cố, vui lòng thử lại sau.";
  }
}

/** Câu thông báo chung cho một lỗi API. Mặc định không dùng `error.message`; trừ các mã spec quy định hiện câu từ server. */
export function messageFor(error: ApiError): string {
  if (error.errorCode === "AUTH_TOO_MANY_ATTEMPTS") return thongBaoKhoaTam(error.retryAfter);
  if (error.errorCode === "AUTH_IP_RATE_LIMITED") return thongBaoChanIp(error.retryAfter);
  if (error.errorCode === "AUTH_RESET_IP_RATE_LIMITED") return thongBaoChanIpDatLai(error.retryAfter);
  if (MA_LOI_DUNG_MESSAGE_SERVER.has(error.errorCode) && error.message.trim().length > 0) {
    return error.message.trim();
  }
  return Object.hasOwn(ERROR_MESSAGES, error.errorCode)
    ? ERROR_MESSAGES[error.errorCode]
    : messageForStatus(error.status);
}

/** Lỗi hệ thống (5xx, mất kết nối) có requestId thì hiện mã tra cứu; lỗi 4xx thì không (AC-7). */
export function requestIdToShow(error: ApiError): string | undefined {
  const isSystemError = error.status >= 500 || error.errorCode === "BACKEND_UNAVAILABLE";
  return isSystemError ? error.requestId || undefined : undefined;
}
