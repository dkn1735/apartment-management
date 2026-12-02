package vn.edu.hust.chungcu.thongbaophi.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Khóa advisory của tính phí và ba truy vấn tồn tại cho cổng {@code KhoaTinhPhi} (spec
 * 0024, AC-11, AC-18). Chỉ đọc {@code doan_tinh_phi} và {@code thong_bao_phi}.
 */
@Repository
public class KhoaTinhPhiRepository {

	/**
	 * Khóa advisory dùng chung: độc quyền khi tính phí, chia sẻ khi xác minh, ngừng,
	 * thay.
	 */
	public static final long KHOA_TINH_PHI = 800_824L;

	private final JdbcClient jdbc;

	public KhoaTinhPhiRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Phải là câu SQL đầu tiên của transaction tính phí. */
	public void khoaDocQuyen() {
		this.jdbc.sql("SELECT pg_advisory_xact_lock(:khoa)").param("khoa", KHOA_TINH_PHI).query(Object.class).list();
	}

	public void khoaChung() {
		this.jdbc.sql("SELECT pg_advisory_xact_lock_shared(:khoa)")
			.param("khoa", KHOA_TINH_PHI)
			.query(Object.class)
			.list();
	}

	public boolean banGhiDaTinhPhi(String[] maBanGhi) {
		if (maBanGhi.length == 0) {
			return false;
		}
		return this.jdbc.sql("SELECT EXISTS (SELECT 1 FROM doan_tinh_phi WHERE ma_ban_ghi_chi_so = ANY(:ma))")
			.param("ma", maBanGhi)
			.query(Boolean.class)
			.single();
	}

	public boolean doanNgungDaTinhPhi(String maDongHo) {
		return this.jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM doan_tinh_phi WHERE ma_dong_ho = :ma AND nguon = 'DOAN_NGUNG')""")
			.param("ma", maDongHo)
			.query(Boolean.class)
			.single();
	}

	public boolean canHoDaCoThongBao(String maCanHo, String ky) {
		return this.jdbc.sql("SELECT EXISTS (SELECT 1 FROM thong_bao_phi WHERE ma_can_ho = :ma AND ky_tinh_phi = :ky)")
			.param("ma", maCanHo)
			.param("ky", ky)
			.query(Boolean.class)
			.single();
	}

}
