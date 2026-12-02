package vn.edu.hust.chungcu.thongbaophi.service;

/**
 * Sự kiện phát sau commit khi có thư mới ở trạng thái chờ gửi (spec 0026, AC-5, AC-11).
 * Không mang dữ liệu: tác vụ gửi tự đọc bảng hàng đợi.
 */
record ThuBaoPhiCanGui() {
}
