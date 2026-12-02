package vn.edu.hust.chungcu.thongbaophi.repository;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Bảng hàng đợi {@code thu_bao_phi} (spec 0026, AC-5, AC-12, AC-15, AC-17): chèn lô, lấy
 * đợt chờ, ghi kết quả, đếm tiến độ. Mọi tham số mảng là {@code String[]} rồi ép kiểu
 * trong SQL.
 */
@Repository
public class ThuBaoPhiRepository {

	/** Một thư cần chèn. */
	public record ThuMoi(String maThongBaoPhi, String maCuDan, int lanGui) {
	}

	/** Một thư đang chờ gửi. */
	public record ThuCho(String maThu, String maThongBaoPhi, String maCuDan) {
	}

	/** Một thư của một thông báo, để xem chi tiết. */
	public record ThuDong(int lanGui, String maCuDan, String trangThai, Instant xuLyLuc) {
	}

	/** Số thư theo trạng thái. */
	public record TienDo(int soChoGui, int soDaGui, int soThatBai, int soBoQua) {
	}

	private final JdbcClient jdbc;

	public ThuBaoPhiRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Một lệnh chèn nhiều dòng, trạng thái {@code 'Chờ gửi'}. */
	public void chen(List<ThuMoi> thu, Instant taoLuc) {
		if (thu.isEmpty()) {
			return;
		}
		this.jdbc.sql("""
				INSERT INTO thu_bao_phi (ma_thong_bao_phi, ma_cu_dan, lan_gui, trang_thai, tao_luc)
				SELECT v.tbp, v.cu_dan, v.lan, 'Chờ gửi', :taoLuc
				FROM unnest(CAST(:tbp AS text[]), CAST(:cuDan AS text[]), CAST(:lan AS smallint[]))
				     AS v (tbp, cu_dan, lan)""")
			.param("taoLuc", taoLuc.atOffset(ZoneOffset.UTC))
			.param("tbp", cot(thu, ThuMoi::maThongBaoPhi))
			.param("cuDan", cot(thu, ThuMoi::maCuDan))
			.param("lan", cot(thu, t -> Integer.toString(t.lanGui())))
			.update();
	}

	/** Lần gửi kế tiếp của mỗi thông báo: {@code max(lan_gui) + 1}, 1 khi chưa có thư. */
	public Map<String, Integer> lanGuiTiepTheo(java.util.Collection<String> maThongBaoPhi) {
		Map<String, Integer> ketQua = new HashMap<>();
		maThongBaoPhi.forEach(ma -> ketQua.put(ma, 1));
		if (maThongBaoPhi.isEmpty()) {
			return ketQua;
		}
		this.jdbc.sql("""
				SELECT ma_thong_bao_phi, max(lan_gui) FROM thu_bao_phi
				WHERE ma_thong_bao_phi = ANY(:ma) GROUP BY ma_thong_bao_phi""")
			.param("ma", maThongBaoPhi.toArray(String[]::new))
			.query((rs, n) -> Map.entry(rs.getString(1), rs.getInt(2) + 1))
			.list()
			.forEach(e -> ketQua.put(e.getKey(), e.getValue()));
		return ketQua;
	}

	/** Cũ nhất trước theo {@code (tao_luc, ma_thu)}. */
	public List<ThuCho> layDotCho(int toiDa) {
		return this.jdbc.sql("""
				SELECT ma_thu, ma_thong_bao_phi, ma_cu_dan FROM thu_bao_phi
				WHERE trang_thai = 'Chờ gửi' ORDER BY tao_luc, ma_thu LIMIT :toiDa""")
			.param("toiDa", toiDa)
			.query((rs, n) -> new ThuCho(rs.getString(1), rs.getString(2), rs.getString(3)))
			.list();
	}

	public boolean coThuCho() {
		return this.jdbc.sql("SELECT EXISTS (SELECT 1 FROM thu_bao_phi WHERE trang_thai = 'Chờ gửi')")
			.query(Boolean.class)
			.single();
	}

	/** Thông báo đang có thư chờ gửi. */
	public boolean dangGui(String maThongBaoPhi) {
		return this.jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM thu_bao_phi WHERE ma_thong_bao_phi = :ma AND trang_thai = 'Chờ gửi')""")
			.param("ma", maThongBaoPhi)
			.query(Boolean.class)
			.single();
	}

	/**
	 * Ghi kết quả của một thư; có điều kiện {@code 'Chờ gửi'} nên hai tác vụ lỡ chạy cùng
	 * lúc không ghi đè nhau.
	 * @return số dòng đã ghi (0 khi thư không còn chờ)
	 */
	public int ghiKetQua(String maThu, String trangThai, Instant xuLyLuc, String loi) {
		return this.jdbc.sql("""
				UPDATE thu_bao_phi SET trang_thai = :trangThai, xu_ly_luc = :xuLy, loi = :loi
				WHERE ma_thu = :ma AND trang_thai = 'Chờ gửi'""")
			.param("trangThai", trangThai)
			.param("xuLy", xuLyLuc.atOffset(ZoneOffset.UTC))
			.param("loi", loi)
			.param("ma", maThu)
			.update();
	}

	/** Số thư của mọi thông báo kỳ của lô, qua mọi lần gửi. */
	public TienDo tienDo(String ky, String[] maCanHo) {
		return this.jdbc
			.sql("""
					SELECT count(*) FILTER (WHERE u.trang_thai = 'Chờ gửi'), count(*) FILTER (WHERE u.trang_thai = 'Đã gửi'),
					       count(*) FILTER (WHERE u.trang_thai = 'Thất bại'), count(*) FILTER (WHERE u.trang_thai = 'Bỏ qua')
					FROM thu_bao_phi u JOIN thong_bao_phi t ON t.ma_thong_bao_phi = u.ma_thong_bao_phi
					WHERE t.ky_tinh_phi = :ky AND t.ma_can_ho = ANY(:ma)""")
			.param("ky", ky)
			.param("ma", maCanHo)
			.query((rs, n) -> new TienDo(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4)))
			.single();
	}

	/** Mọi thư của thông báo, chưa sắp thứ tự (service sắp theo họ tên). */
	public List<ThuDong> cuaThongBao(String maThongBaoPhi) {
		return this.jdbc.sql("""
				SELECT lan_gui, ma_cu_dan, trang_thai, xu_ly_luc FROM thu_bao_phi
				WHERE ma_thong_bao_phi = :ma""")
			.param("ma", maThongBaoPhi)
			.query((rs, n) -> new ThuDong(rs.getInt(1), rs.getString(2), rs.getString(3),
					(rs.getTimestamp(4) == null) ? null : rs.getTimestamp(4).toInstant()))
			.list();
	}

	private static <T> String[] cot(List<T> dong, Function<T, String> lay) {
		return dong.stream().map(lay).toArray(String[]::new);
	}

}
