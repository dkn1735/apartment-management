package vn.edu.hust.chungcu.chiso.repository;

/** Mảnh SQL dùng chung của {@code bang_ghi_chi_so} (spec 0018, Thuật ngữ). */
final class SqlBanGhi {

	private SqlBanGhi() {
	}

	/**
	 * Bản ghi đã ghi nhận có kỳ lớn nhất, nguồn của {@code chiSoGanNhat} (0017) và
	 * {@code chiSoKyTruoc} (0018).
	 * @param cot cột cần lấy, bí danh bảng là {@code b}
	 * @param maDongHo biểu thức SQL cho mã đồng hồ
	 * @param dieuKien điều kiện thêm, rỗng hoặc bắt đầu bằng {@code " AND "}
	 */
	static String ghiNhanGanNhat(String cot, String maDongHo, String dieuKien) {
		return "SELECT " + cot + " FROM bang_ghi_chi_so b WHERE b.ma_dong_ho = " + maDongHo
				+ " AND b.trang_thai_ghi = 'Đã ghi nhận' AND b.chi_so_hien_tai IS NOT NULL" + dieuKien
				+ " ORDER BY b.ky_ghi_chi_so DESC LIMIT 1";
	}

}
