package vn.edu.hust.chungcu.hotro.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.hotro.dto.BuocDongThoiGian;
import vn.edu.hust.chungcu.hotro.dto.ChiTietPhieuHoTro;
import vn.edu.hust.chungcu.hotro.dto.TomTatPhieuHoTro;

/**
 * Đọc phiếu yêu cầu hỗ trợ (spec 0038). Câu đọc nối {@code can_ho}, {@code tang} và các
 * bảng định danh trong một câu SQL chỉ để lấy tòa, tên hiển thị và nhãn vai trò, tránh
 * N+1.
 */
@Repository
public class PhieuHoTroQuery {

	/**
	 * Phạm vi phiếu của người gọi: các căn (khi là cư dân) và các tòa (khi là BQL hoặc kỹ
	 * thuật). Cả hai rỗng nghĩa là không thấy phiếu nào.
	 */
	public record PhamViPhieu(List<String> maCanHo, List<String> maToaNha) {

		public PhamViPhieu {
			maCanHo = List.copyOf(maCanHo);
			maToaNha = List.copyOf(maToaNha);
		}

		public boolean rong() {
			return this.maCanHo.isEmpty() && this.maToaNha.isEmpty();
		}

		/**
		 * Điều kiện SQL của phạm vi trên bí danh {@code p} (phiếu) và {@code tg} (tầng),
		 * kèm tham số đã đặt vào {@code params}. Chỉ gọi khi {@link #rong()} là false.
		 */
		public String dieuKien(Map<String, Object> params) {
			List<String> dieuKien = new ArrayList<>();
			if (!this.maCanHo.isEmpty()) {
				dieuKien.add("p.ma_can_ho IN (:canHo)");
				params.put("canHo", this.maCanHo);
			}
			if (!this.maToaNha.isEmpty()) {
				dieuKien.add("tg.ma_toa_nha IN (:toaNha)");
				params.put("toaNha", this.maToaNha);
			}
			return "(" + String.join(" OR ", dieuKien) + ")";
		}

	}

	private static final String CHI_TIET = """
			SELECT p.ma_ticket, p.ma_can_ho, tg.ma_toa_nha, p.phan_loai_su_co, p.tieu_de, p.mo_ta_chi_tiet, p.vi_tri,
			       p.trang_thai_ticket, p.muc_do_uu_tien, p.thoi_gian_gui, gui.ho_ten AS nguoi_gui,
			       ktv.ho_ten AS ky_thuat_vien, p.han_hoan_thanh_sla, p.thoi_gian_hoan_thanh, p.ket_qua_tuan_thu_sla,
			       p.ly_do_tu_choi_hoac_tam_hoan, p.ket_qua_nghiem_thu
			FROM phieu_yeu_cau_ho_tro p
			JOIN can_ho c ON c.ma_can_ho = p.ma_can_ho
			JOIN tang tg ON tg.ma_tang = c.ma_tang
			LEFT JOIN cu_dan cd ON cd.ma_cu_dan = p.ma_cu_dan
			LEFT JOIN nguoi_dung_he_thong gui ON gui.ma_nguoi_dung = cd.ma_nguoi_dung
			LEFT JOIN nhan_vien_ky_thuat nv ON nv.ma_nv = p.ma_nv_ky_thuat
			LEFT JOIN nguoi_dung_he_thong ktv ON ktv.ma_nguoi_dung = nv.ma_nguoi_dung
			WHERE p.ma_ticket = :ma AND """;

	private static final String DONG_THOI_GIAN = """
			SELECT l.trang_thai, l.thoi_diem, l.ghi_chu,
			       CASE WHEN cd.ma_cu_dan IS NOT NULL THEN 'Cư dân ' || n.ho_ten
			            WHEN b.ma_nv IS NOT NULL THEN 'Ban quản lý'
			            WHEN k.ma_nv IS NOT NULL THEN 'Kỹ thuật viên'
			            ELSE 'Nhân viên vận hành' END AS nguoi_thuc_hien
			FROM lich_su_phieu_ho_tro l
			JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = l.ma_nguoi_thuc_hien
			LEFT JOIN cu_dan cd ON cd.ma_nguoi_dung = n.ma_nguoi_dung
			LEFT JOIN nhan_vien_bql b ON b.ma_nguoi_dung = n.ma_nguoi_dung
			LEFT JOIN nhan_vien_ky_thuat k ON k.ma_nguoi_dung = n.ma_nguoi_dung
			WHERE l.ma_ticket = :ma
			ORDER BY l.thoi_diem, l.ma_lich_su""";

	private static final String TU_DANH_SACH = """
			FROM phieu_yeu_cau_ho_tro p
			LEFT JOIN cu_dan cd ON cd.ma_cu_dan = p.ma_cu_dan
			LEFT JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = cd.ma_nguoi_dung
			WHERE p.ma_can_ho IN (:canHo)""";

	private final JdbcClient jdbc;

	public PhieuHoTroQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Chi tiết phiếu trong phạm vi; rỗng khi không tồn tại hoặc ngoài phạm vi. */
	public Optional<ChiTietPhieuHoTro> chiTiet(String maTicket, PhamViPhieu phamVi) {
		if (phamVi.rong()) {
			return Optional.empty();
		}
		Map<String, Object> params = new LinkedHashMap<>();
		params.put("ma", maTicket);
		return this.jdbc.sql(CHI_TIET + phamVi.dieuKien(params))
			.params(params)
			.query(PhieuHoTroQuery::dongChiTiet)
			.optional()
			.map((dong) -> dong.apply(dongThoiGian(maTicket)));
	}

	/** Số phiếu của các căn, lọc theo trạng thái nếu có. */
	public long dem(List<String> maCanHo, String trangThai) {
		if (maCanHo.isEmpty()) {
			return 0;
		}
		return this.jdbc.sql("SELECT count(*) " + TU_DANH_SACH + locTrangThai(trangThai))
			.params(thamSo(maCanHo, trangThai))
			.query(Long.class)
			.single();
	}

	/** Một trang phiếu của các căn, mới nhất trước. */
	public List<TomTatPhieuHoTro> trang(List<String> maCanHo, String trangThai, TrangYeuCau trang) {
		if (maCanHo.isEmpty()) {
			return List.of();
		}
		return this.jdbc.sql("""
				SELECT p.ma_ticket, p.ma_can_ho, p.phan_loai_su_co, p.tieu_de, p.trang_thai_ticket, p.muc_do_uu_tien,
				       p.thoi_gian_gui, n.ho_ten AS nguoi_gui
				""" + TU_DANH_SACH + locTrangThai(trangThai) + """

				ORDER BY p.thoi_gian_gui DESC, p.ma_ticket DESC
				LIMIT :size OFFSET :offset""")
			.params(thamSo(maCanHo, trangThai))
			.param("size", trang.size())
			.param("offset", trang.offset())
			.query((rs, rowNum) -> new TomTatPhieuHoTro(rs.getString("ma_ticket"), rs.getString("ma_can_ho"),
					rs.getString("phan_loai_su_co"), rs.getString("tieu_de"), rs.getString("trang_thai_ticket"),
					rs.getString("muc_do_uu_tien"), thoiDiem(rs, "thoi_gian_gui"), rs.getString("nguoi_gui")))
			.list();
	}

	private List<BuocDongThoiGian> dongThoiGian(String maTicket) {
		return this.jdbc.sql(DONG_THOI_GIAN)
			.param("ma", maTicket)
			.query((rs, rowNum) -> new BuocDongThoiGian(rs.getString("trang_thai"), thoiDiem(rs, "thoi_diem"),
					rs.getString("nguoi_thuc_hien"), rs.getString("ghi_chu")))
			.list();
	}

	private static String locTrangThai(String trangThai) {
		return (trangThai != null) ? " AND p.trang_thai_ticket = :trangThai" : "";
	}

	private static Map<String, Object> thamSo(List<String> maCanHo, String trangThai) {
		Map<String, Object> params = new LinkedHashMap<>();
		params.put("canHo", maCanHo);
		if (trangThai != null) {
			params.put("trangThai", trangThai);
		}
		return params;
	}

	private static Function<List<BuocDongThoiGian>, ChiTietPhieuHoTro> dongChiTiet(ResultSet rs, int rowNum)
			throws SQLException {
		String maTicket = rs.getString("ma_ticket");
		String maCanHo = rs.getString("ma_can_ho");
		String maToaNha = rs.getString("ma_toa_nha");
		String phanLoai = rs.getString("phan_loai_su_co");
		String tieuDe = rs.getString("tieu_de");
		String moTa = rs.getString("mo_ta_chi_tiet");
		String viTri = rs.getString("vi_tri");
		String trangThai = rs.getString("trang_thai_ticket");
		String mucDo = rs.getString("muc_do_uu_tien");
		Instant gui = thoiDiem(rs, "thoi_gian_gui");
		String nguoiGui = rs.getString("nguoi_gui");
		String kyThuatVien = rs.getString("ky_thuat_vien");
		Instant han = thoiDiem(rs, "han_hoan_thanh_sla");
		Instant xong = thoiDiem(rs, "thoi_gian_hoan_thanh");
		String ketQuaSla = rs.getString("ket_qua_tuan_thu_sla");
		String lyDo = rs.getString("ly_do_tu_choi_hoac_tam_hoan");
		String nghiemThu = rs.getString("ket_qua_nghiem_thu");
		return (dongThoiGian) -> new ChiTietPhieuHoTro(maTicket, maCanHo, maToaNha, phanLoai, tieuDe, moTa, viTri,
				trangThai, mucDo, gui, nguoiGui, kyThuatVien, han, xong, ketQuaSla, lyDo, nghiemThu, dongThoiGian,
				List.of());
	}

	private static Instant thoiDiem(ResultSet rs, String cot) throws SQLException {
		OffsetDateTime value = rs.getObject(cot, OffsetDateTime.class);
		return (value != null) ? value.toInstant() : null;
	}

}
