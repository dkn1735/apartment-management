package vn.edu.hust.chungcu.thongbaophi.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Ghi thông báo phí theo lô (spec 0024, AC-10, AC-13): số câu SQL không tăng theo số căn.
 * Mọi tham số mảng là {@code String[]} rồi ép kiểu trong SQL.
 */
@Repository
public class ThongBaoPhiGhi {

	/** Một thông báo mới hoặc cần cập nhật tiền. */
	public record Tien(String ma, BigDecimal tong) {
	}

	/** Một căn cần thông báo mới. */
	public record Moi(String maCanHo, BigDecimal tong) {
	}

	/** Một dòng chi tiết của một thông báo. */
	public record Dong(String maThongBaoPhi, String maBieuPhi, String tenKhoanMuc, BigDecimal soLuong,
			BigDecimal donGia, BigDecimal thanhTien, String khoanPhi, Integer bac, int thuTu, String ghiChu) {
	}

	/** Một đoạn tiêu thụ đã tính. */
	public record Doan(String maDongHo, String nguon, String maThongBaoPhi, String maBanGhi, BigDecimal luong) {
	}

	private final JdbcClient jdbc;

	public ThongBaoPhiGhi(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Xóa thông báo; {@code CASCADE} dọn dòng chi tiết và đoạn của chúng. */
	public void xoa(List<String> ma) {
		if (!ma.isEmpty()) {
			this.jdbc.sql("DELETE FROM thong_bao_phi WHERE ma_thong_bao_phi = ANY(:ma)")
				.param("ma", ma.toArray(String[]::new))
				.update();
		}
	}

	/** Thông báo được giữ nên {@code CASCADE} không chạy: xóa tường minh hai bảng con. */
	public void xoaChiTiet(List<String> ma) {
		if (ma.isEmpty()) {
			return;
		}
		String[] mang = ma.toArray(String[]::new);
		this.jdbc.sql("DELETE FROM chi_tiet_khoan_phi WHERE ma_thong_bao_phi = ANY(:ma)").param("ma", mang).update();
		this.jdbc.sql("DELETE FROM doan_tinh_phi WHERE ma_thong_bao_phi = ANY(:ma)").param("ma", mang).update();
	}

	public void capNhat(List<Tien> tien, String maKeToan, LocalDate han, Instant luc) {
		if (tien.isEmpty()) {
			return;
		}
		this.jdbc.sql("""
				UPDATE thong_bao_phi t SET ma_ke_toan = :keToan, han_thanh_toan = :han, tinh_luc = :luc,
				       tong_tien_phai_thu = v.tong, du_no_con_lai = v.tong
				FROM unnest(CAST(:ma AS text[]), CAST(:tong AS numeric[])) AS v (ma, tong)
				WHERE t.ma_thong_bao_phi = v.ma""")
			.param("keToan", maKeToan)
			.param("han", han)
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.param("ma", cot(tien, Tien::ma))
			.param("tong", cot(tien, t -> so(t.tong())))
			.update();
	}

	/** Tạo bản nháp mới; trả bản đồ mã căn sang mã thông báo vừa sinh. */
	public Map<String, String> tao(List<Moi> moi, String maKeToan, LocalDate han, String ky, Instant luc) {
		Map<String, String> ketQua = new LinkedHashMap<>();
		if (moi.isEmpty()) {
			return ketQua;
		}
		RowCallbackHandler doc = rs -> ketQua.put(rs.getString("ma_can_ho"), rs.getString("ma_thong_bao_phi"));
		this.jdbc.sql("""
				INSERT INTO thong_bao_phi (ma_can_ho, ma_ke_toan, ky_tinh_phi, han_thanh_toan, tong_tien_phai_thu,
				    du_no_con_lai, tinh_luc)
				SELECT v.ma_can_ho, :keToan, :ky, :han, v.tong, v.tong, :luc
				FROM unnest(CAST(:maCan AS text[]), CAST(:tong AS numeric[])) AS v (ma_can_ho, tong)
				RETURNING ma_can_ho, ma_thong_bao_phi""")
			.param("keToan", maKeToan)
			.param("ky", ky)
			.param("han", han)
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.param("maCan", cot(moi, Moi::maCanHo))
			.param("tong", cot(moi, m -> so(m.tong())))
			.query(doc);
		return ketQua;
	}

	public void themDong(List<Dong> dong) {
		if (dong.isEmpty()) {
			return;
		}
		this.jdbc.sql("""
				INSERT INTO chi_tiet_khoan_phi (ma_thong_bao_phi, ma_bieu_phi, ten_khoan_muc, so_luong_tieu_thu,
				    don_gia_ap_dung, thanh_tien, khoan_phi, bac, thu_tu, ghi_chu)
				SELECT * FROM unnest(CAST(:tbp AS text[]), CAST(:bieuPhi AS text[]), CAST(:ten AS text[]),
				    CAST(:soLuong AS numeric[]), CAST(:donGia AS numeric[]), CAST(:thanhTien AS numeric[]),
				    CAST(:khoan AS text[]), CAST(:bac AS smallint[]), CAST(:thuTu AS smallint[]),
				    CAST(:ghiChu AS text[]))""")
			.param("tbp", cot(dong, Dong::maThongBaoPhi))
			.param("bieuPhi", cot(dong, Dong::maBieuPhi))
			.param("ten", cot(dong, Dong::tenKhoanMuc))
			.param("soLuong", cot(dong, d -> so(d.soLuong())))
			.param("donGia", cot(dong, d -> so(d.donGia())))
			.param("thanhTien", cot(dong, d -> so(d.thanhTien())))
			.param("khoan", cot(dong, Dong::khoanPhi))
			.param("bac", cot(dong, d -> (d.bac() == null) ? null : d.bac().toString()))
			.param("thuTu", cot(dong, d -> Integer.toString(d.thuTu())))
			.param("ghiChu", cot(dong, Dong::ghiChu))
			.update();
	}

	public void themDoan(List<Doan> doan, String ky) {
		if (doan.isEmpty()) {
			return;
		}
		this.jdbc
			.sql("""
					INSERT INTO doan_tinh_phi (ma_dong_ho, ky_tinh_phi, nguon, ma_thong_bao_phi, ma_ban_ghi_chi_so,
					    luong_tieu_thu)
					SELECT v.ma_dong_ho, :ky, v.nguon, v.tbp, v.ban_ghi, v.luong
					FROM unnest(CAST(:dongHo AS text[]), CAST(:nguon AS text[]), CAST(:tbp AS text[]),
					    CAST(:banGhi AS text[]), CAST(:luong AS numeric[])) AS v (ma_dong_ho, nguon, tbp, ban_ghi, luong)""")
			.param("ky", ky)
			.param("dongHo", cot(doan, Doan::maDongHo))
			.param("nguon", cot(doan, Doan::nguon))
			.param("tbp", cot(doan, Doan::maThongBaoPhi))
			.param("banGhi", cot(doan, Doan::maBanGhi))
			.param("luong", cot(doan, d -> so(d.luong())))
			.update();
	}

	private static String so(BigDecimal so) {
		return so.toPlainString();
	}

	private static <T> String[] cot(List<T> dong, Function<T, String> lay) {
		return dong.stream().map(lay).toArray(String[]::new);
	}

}
