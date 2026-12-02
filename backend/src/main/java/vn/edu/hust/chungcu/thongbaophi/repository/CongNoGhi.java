package vn.edu.hust.chungcu.thongbaophi.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;

/**
 * Khóa dòng và ghi ba cột tiền của {@code thong_bao_phi} cho {@code thanhtoan} (spec
 * 0027). Không ghi cột phát hành.
 */
@Repository
public class CongNoGhi {

	private final JdbcClient jdbc;

	public CongNoGhi(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Khóa {@code FOR NO KEY UPDATE} theo mã tăng dần; trả ảnh chụp không có trạng thái
	 * hiển thị.
	 */
	public List<CongNo> khoa(String[] ma) {
		return this.jdbc.sql("""
				SELECT ma_thong_bao_phi, ma_can_ho, ky_tinh_phi, trang_thai_phat_hanh, han_thanh_toan,
				       tong_tien_phai_thu, so_tien_da_thu, du_no_con_lai, trang_thai_thanh_toan
				FROM thong_bao_phi WHERE ma_thong_bao_phi = ANY(:ma)
				ORDER BY ma_thong_bao_phi FOR NO KEY UPDATE""")
			.param("ma", ma)
			.query((rs, n) -> new CongNo(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
					rs.getObject(5, LocalDate.class), rs.getBigDecimal(6), rs.getBigDecimal(7), rs.getBigDecimal(8),
					rs.getString(9), null))
			.list();
	}

	/**
	 * Ghi số đã thu, dư nợ và trạng thái theo số; {@code false} khi số ngoài khoảng 0 tới
	 * tổng phải thu.
	 */
	public boolean ghiDaThu(String ma, BigDecimal soTienDaThu) {
		return this.jdbc.sql("""
				UPDATE thong_bao_phi SET so_tien_da_thu = :da, du_no_con_lai = tong_tien_phai_thu - :da,
				       trang_thai_thanh_toan = CASE WHEN :da = tong_tien_phai_thu THEN 'Đã thanh toán'
				                                    WHEN :da > 0 THEN 'Đã thanh toán một phần'
				                                    ELSE 'Chưa thanh toán' END
				WHERE ma_thong_bao_phi = :ma AND :da >= 0 AND :da <= tong_tien_phai_thu""")
			.param("da", soTienDaThu)
			.param("ma", ma)
			.update() == 1;
	}

}
