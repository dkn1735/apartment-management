package vn.edu.hust.chungcu.thongbaophi.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Các truy vấn đọc của phát hành và gửi lại (spec 0026, AC-3, AC-10, AC-12, AC-15). Tập
 * mã căn truyền vào là {@code String[]}; không truy vấn nào lọc theo phạm vi vì nơi gọi
 * đã thu hẹp tập căn của lô.
 */
@Repository
public class PhatHanhQuery {

	/**
	 * Số liệu của bản nháp trong lô; {@code hanSomNhat} là hạn sớm nhất không sau hôm
	 * nay.
	 */
	public record TomTatBanNhap(int soBanNhap, BigDecimal tong, int soCoGhiChu, int soHanDaQua, LocalDate hanSomNhat) {
	}

	/** Số thông báo kỳ của lô theo trạng thái phát hành, và số đang gửi. */
	public record DemTrangThai(int soDaPhatHanh, int soGuiThatBai, int soDangGui) {
	}

	/** Một thông báo gửi thất bại và không đang gửi. */
	public record ThatBai(String maThongBaoPhi, String maCanHo) {
	}

	/** Dữ liệu email đọc lúc gửi: không đổi sau phát hành. */
	public record DuLieuEmail(String maThongBaoPhi, String maCanHo, String kyTinhPhi, BigDecimal tong, LocalDate han) {
	}

	private final JdbcClient jdbc;

	public PhatHanhQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public TomTatBanNhap tomTatBanNhap(String ky, String[] maCanHo, LocalDate homNay) {
		return this.jdbc.sql("""
				SELECT count(*), COALESCE(SUM(t.tong_tien_phai_thu), 0),
				       count(*) FILTER (WHERE EXISTS (SELECT 1 FROM chi_tiet_khoan_phi c
				                        WHERE c.ma_thong_bao_phi = t.ma_thong_bao_phi AND c.ghi_chu IS NOT NULL)),
				       count(*) FILTER (WHERE t.han_thanh_toan <= :homNay),
				       min(t.han_thanh_toan) FILTER (WHERE t.han_thanh_toan <= :homNay)
				FROM thong_bao_phi t
				WHERE t.ky_tinh_phi = :ky AND t.ma_can_ho = ANY(:ma) AND t.trang_thai_phat_hanh = 'Bản nháp'""")
			.param("ky", ky)
			.param("ma", maCanHo)
			.param("homNay", homNay)
			.query((rs, n) -> new TomTatBanNhap(rs.getInt(1), rs.getBigDecimal(2), rs.getInt(3), rs.getInt(4),
					rs.getObject(5, LocalDate.class)))
			.single();
	}

	/** Mã căn của các bản nháp trong lô, để lấy người nhận. */
	public List<String> canCuaBanNhap(String ky, String[] maCanHo) {
		return this.jdbc.sql("""
				SELECT ma_can_ho FROM thong_bao_phi
				WHERE ky_tinh_phi = :ky AND ma_can_ho = ANY(:ma) AND trang_thai_phat_hanh = 'Bản nháp'
				ORDER BY ma_can_ho""").param("ky", ky).param("ma", maCanHo).query(String.class).list();
	}

	public DemTrangThai demTrangThai(String ky, String[] maCanHo) {
		return this.jdbc.sql("""
				SELECT count(*) FILTER (WHERE t.trang_thai_phat_hanh = 'Đã phát hành'),
				       count(*) FILTER (WHERE t.trang_thai_phat_hanh = 'Gửi thông báo thất bại'),
				       count(*) FILTER (WHERE EXISTS (SELECT 1 FROM thu_bao_phi u
				                        WHERE u.ma_thong_bao_phi = t.ma_thong_bao_phi AND u.trang_thai = 'Chờ gửi'))
				FROM thong_bao_phi t
				WHERE t.ky_tinh_phi = :ky AND t.ma_can_ho = ANY(:ma)""")
			.param("ky", ky)
			.param("ma", maCanHo)
			.query((rs, n) -> new DemTrangThai(rs.getInt(1), rs.getInt(2), rs.getInt(3)))
			.single();
	}

	/**
	 * Thông báo gửi thất bại và không có thư nào đang chờ: đối tượng của gửi lại theo lô.
	 */
	public List<ThatBai> thatBaiKhongDangGui(String ky, String[] maCanHo) {
		return this.jdbc
			.sql("""
					SELECT t.ma_thong_bao_phi, t.ma_can_ho FROM thong_bao_phi t
					WHERE t.ky_tinh_phi = :ky AND t.ma_can_ho = ANY(:ma) AND t.trang_thai_phat_hanh = 'Gửi thông báo thất bại'
					  AND NOT EXISTS (SELECT 1 FROM thu_bao_phi u
					                  WHERE u.ma_thong_bao_phi = t.ma_thong_bao_phi AND u.trang_thai = 'Chờ gửi')
					ORDER BY t.ma_can_ho""")
			.param("ky", ky)
			.param("ma", maCanHo)
			.query((rs, n) -> new ThatBai(rs.getString(1), rs.getString(2)))
			.list();
	}

	/**
	 * Dữ liệu email theo lô; không lọc theo phạm vi vì tác vụ nền không có người gọi. Chỉ
	 * tác vụ gửi dùng hàm này.
	 */
	public Map<String, DuLieuEmail> duLieuEmail(Collection<String> maThongBaoPhi) {
		if (maThongBaoPhi.isEmpty()) {
			return Map.of();
		}
		return this.jdbc.sql("""
				SELECT ma_thong_bao_phi, ma_can_ho, ky_tinh_phi, tong_tien_phai_thu, han_thanh_toan
				FROM thong_bao_phi WHERE ma_thong_bao_phi = ANY(:ma)""")
			.param("ma", maThongBaoPhi.toArray(String[]::new))
			.query((rs, n) -> new DuLieuEmail(rs.getString(1), rs.getString(2), rs.getString(3), rs.getBigDecimal(4),
					rs.getObject(5, LocalDate.class)))
			.list()
			.stream()
			.collect(Collectors.toMap(DuLieuEmail::maThongBaoPhi, Function.identity()));
	}

}
