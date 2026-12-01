package vn.edu.hust.chungcu.canho.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.canho.dto.KhuVucViTri;

/**
 * Tòa của căn hộ và khu vực dùng chung theo tập mã (spec 0017). Tập đầu vào khác rỗng.
 */
@Repository
public class ViTriLapQuery {

	private static final String CHON_KHU_VUC = "SELECT ma_khu_vuc, ten_khu_vuc, ma_toa_nha FROM khu_vuc_dung_chung ";

	private final JdbcClient jdbc;

	public ViTriLapQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Map<String, String> toaNhaCuaCanHo(Collection<String> maCanHo) {
		Map<String, String> ketQua = new LinkedHashMap<>();
		RowCallbackHandler doc = (rs) -> ketQua.put(rs.getString("ma_can_ho"), rs.getString("ma_toa_nha"));
		this.jdbc.sql("""
				SELECT c.ma_can_ho, g.ma_toa_nha FROM can_ho c JOIN tang g ON g.ma_tang = c.ma_tang
				WHERE c.ma_can_ho IN (:ma)""").param("ma", maCanHo).query(doc);
		return ketQua;
	}

	public List<KhuVucViTri> khuVucThuocToa(Collection<String> maToaNha) {
		return this.jdbc.sql(CHON_KHU_VUC + "WHERE ma_toa_nha IN (:ma)")
			.param("ma", maToaNha)
			.query(ViTriLapQuery::dong)
			.list();
	}

	public Optional<KhuVucViTri> khuVuc(String maKhuVuc) {
		return this.jdbc.sql(CHON_KHU_VUC + "WHERE ma_khu_vuc = :ma")
			.param("ma", maKhuVuc)
			.query(ViTriLapQuery::dong)
			.optional();
	}

	private static KhuVucViTri dong(ResultSet rs, int rowNum) throws SQLException {
		return new KhuVucViTri(rs.getString("ma_khu_vuc"), rs.getString("ten_khu_vuc"), rs.getString("ma_toa_nha"));
	}

}
