package vn.edu.hust.chungcu.hotro.repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroQuery.PhamViPhieu;

/** Đọc bảng nối {@code tep_dinh_kem} của phiếu hỗ trợ (spec 0039). */
@Repository
public class TepPhieuHoTroQuery {

	/** Một dòng bảng nối: mã {@code TEP} và mã {@code TLT} của kho. */
	public record TepCuaPhieu(String maTep, String maTepLuuTru) {
	}

	private final JdbcClient jdbc;

	public TepPhieuHoTroQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Theo thứ tự cư dân chọn, vì các dòng được chèn theo thứ tự mảng (AC-8). */
	public List<TepCuaPhieu> cuaPhieu(String maTicket) {
		return this.jdbc.sql("SELECT ma_tep, ma_tep_luu_tru FROM tep_dinh_kem WHERE ma_ticket = :ma ORDER BY ma_tep")
			.param("ma", maTicket)
			.query((rs, rowNum) -> new TepCuaPhieu(rs.getString("ma_tep"), rs.getString("ma_tep_luu_tru")))
			.list();
	}

	/**
	 * Mã {@code TLT} của tệp thuộc phiếu và phiếu nằm trong phạm vi; rỗng ở mọi ca khác
	 * (AC-11).
	 */
	public Optional<String> maTepLuuTru(String maTicket, String maTep, PhamViPhieu phamVi) {
		if (phamVi.rong()) {
			return Optional.empty();
		}
		Map<String, Object> params = new LinkedHashMap<>();
		params.put("ticket", maTicket);
		params.put("tep", maTep);
		return this.jdbc.sql("""
				SELECT t.ma_tep_luu_tru
				FROM tep_dinh_kem t
				JOIN phieu_yeu_cau_ho_tro p ON p.ma_ticket = t.ma_ticket
				JOIN can_ho c ON c.ma_can_ho = p.ma_can_ho
				JOIN tang tg ON tg.ma_tang = c.ma_tang
				WHERE t.ma_ticket = :ticket AND t.ma_tep = :tep AND """ + phamVi.dieuKien(params))
			.params(params)
			.query(String.class)
			.optional();
	}

}
