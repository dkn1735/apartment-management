package vn.edu.hust.chungcu.thongbaophi.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Các lệnh ghi trạng thái phát hành của {@code thong_bao_phi} (spec 0026, AC-4, AC-5,
 * AC-13). Mỗi lệnh chỉ ghi cột {@code trang_thai_phat_hanh} và ba cột phát hành; không
 * bao giờ chạm cột tiền hay {@code trang_thai_thanh_toan}.
 */
@Repository
public class PhatHanhGhi {

	/** Một thông báo vừa chuyển khỏi bản nháp. */
	public record DaPhatHanh(String maThongBaoPhi, String maCanHo, BigDecimal tong) {
	}

	private final JdbcClient jdbc;

	public PhatHanhGhi(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Khóa dòng theo mã tăng dần trước mọi UPDATE nhiều dòng, để không deadlock với
	 * {@code thanhtoan} (spec 0027, Decision).
	 */
	private void khoaTheoThuTu(String sql, java.util.function.Consumer<JdbcClient.StatementSpec> tham) {
		JdbcClient.StatementSpec spec = this.jdbc.sql(sql + " ORDER BY ma_thong_bao_phi FOR NO KEY UPDATE");
		tham.accept(spec);
		spec.query(Object.class).list();
	}

	/**
	 * Chuyển mọi bản nháp của lô sang {@code 'Đã phát hành'} bằng một lệnh có điều kiện
	 * {@code 'Bản nháp'}, nên không bao giờ phát hành hai lần.
	 * @param hanMoi {@code null} là giữ hạn của từng bản nháp
	 */
	public List<DaPhatHanh> phatHanh(String ky, String[] maCanHo, LocalDate homNay, Instant bayGio, String maKeToan,
			LocalDate hanMoi) {
		khoaTheoThuTu("""
				SELECT ma_thong_bao_phi FROM thong_bao_phi
				WHERE ky_tinh_phi = :ky AND ma_can_ho = ANY(:ma) AND trang_thai_phat_hanh = 'Bản nháp'""",
				q -> q.param("ky", ky).param("ma", maCanHo));
		return this.jdbc.sql("""
				UPDATE thong_bao_phi SET trang_thai_phat_hanh = 'Đã phát hành', ngay_phat_hanh = :homNay,
				       phat_hanh_luc = :bayGio, ma_ke_toan_phat_hanh = :keToan,
				       han_thanh_toan = COALESCE(CAST(:han AS date), han_thanh_toan)
				WHERE ky_tinh_phi = :ky AND ma_can_ho = ANY(:ma) AND trang_thai_phat_hanh = 'Bản nháp'
				RETURNING ma_thong_bao_phi, ma_can_ho, tong_tien_phai_thu""")
			.param("homNay", homNay)
			.param("bayGio", bayGio.atOffset(ZoneOffset.UTC))
			.param("keToan", maKeToan)
			.param("han", hanMoi)
			.param("ky", ky)
			.param("ma", maCanHo)
			.query((rs, n) -> new DaPhatHanh(rs.getString(1), rs.getString(2), rs.getBigDecimal(3)))
			.list();
	}

	/** Căn không có người nhận: đổi thẳng sang {@code 'Gửi thông báo thất bại'}. */
	public void doiSangGuiThatBai(Collection<String> maThongBaoPhi) {
		if (maThongBaoPhi.isEmpty()) {
			return;
		}
		khoaTheoThuTu("""
				SELECT ma_thong_bao_phi FROM thong_bao_phi
				WHERE ma_thong_bao_phi = ANY(:ma) AND trang_thai_phat_hanh <> 'Bản nháp'""",
				q -> q.param("ma", maThongBaoPhi.toArray(String[]::new)));
		this.jdbc.sql("""
				UPDATE thong_bao_phi SET trang_thai_phat_hanh = 'Gửi thông báo thất bại'
				WHERE ma_thong_bao_phi = ANY(:ma) AND trang_thai_phat_hanh <> 'Bản nháp'""")
			.param("ma", maThongBaoPhi.toArray(String[]::new))
			.update();
	}

	/**
	 * Suy trạng thái sau gửi: các thông báo không còn thư đang chờ thành
	 * {@code 'Đã phát hành'} nếu từng có thư {@code 'Đã gửi'} ở bất kỳ lần gửi nào, ngược
	 * lại {@code 'Gửi thông báo thất bại'}.
	 */
	public void suyTrangThaiSauGui(Collection<String> maThongBaoPhi) {
		if (maThongBaoPhi.isEmpty()) {
			return;
		}
		khoaTheoThuTu("""
				SELECT ma_thong_bao_phi FROM thong_bao_phi
				WHERE ma_thong_bao_phi = ANY(:ma) AND trang_thai_phat_hanh <> 'Bản nháp'""",
				q -> q.param("ma", maThongBaoPhi.toArray(String[]::new)));
		this.jdbc.sql("""
				UPDATE thong_bao_phi t SET trang_thai_phat_hanh = CASE
				    WHEN EXISTS (SELECT 1 FROM thu_bao_phi u
				                 WHERE u.ma_thong_bao_phi = t.ma_thong_bao_phi AND u.trang_thai = 'Đã gửi')
				    THEN 'Đã phát hành' ELSE 'Gửi thông báo thất bại' END
				WHERE t.ma_thong_bao_phi = ANY(:ma) AND t.trang_thai_phat_hanh <> 'Bản nháp'
				  AND NOT EXISTS (SELECT 1 FROM thu_bao_phi u
				                  WHERE u.ma_thong_bao_phi = t.ma_thong_bao_phi AND u.trang_thai = 'Chờ gửi')""")
			.param("ma", maThongBaoPhi.toArray(String[]::new))
			.update();
	}

}
