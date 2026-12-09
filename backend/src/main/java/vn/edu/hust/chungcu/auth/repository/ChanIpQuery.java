package vn.edu.hust.chungcu.auth.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;

/**
 * Danh sách IP đang bị chặn, gộp hai bảng bộ đếm bằng {@code UNION ALL} (spec 0032). Chỉ
 * lấy dòng đang chặn ({@code khoa_tam_den > now}); dòng đang đếm hay hết chặn không xuất
 * hiện.
 */
@Repository
public class ChanIpQuery {

	private static final String HOP = """
			FROM (
			  SELECT 'DANG_NHAP' AS loai, khoa_ip, khoa_tam_den FROM dang_nhap_sai_ip
			  UNION ALL
			  SELECT 'QUEN_MAT_KHAU', khoa_ip, khoa_tam_den FROM yeu_cau_dat_lai_ip
			) c""";

	private final JdbcClient jdbc;

	public ChanIpQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public record DongChanIp(LoaiChanIp loai, String khoaIp, Instant khoaTamDen) {
	}

	public long dem(BoLocChanIp boLoc, Instant now) {
		DieuKien dk = DieuKien.tu(boLoc, now);
		return this.jdbc.sql("SELECT count(*) " + HOP + " " + dk.where())
			.params(dk.params())
			.query(Long.class)
			.single();
	}

	/** Một trang; thứ tự phụ cố định để phân trang ổn định (AC-2). */
	public List<DongChanIp> danhSach(BoLocChanIp boLoc, TrangYeuCau trang, Instant now) {
		DieuKien dk = DieuKien.tu(boLoc, now);
		String huong = (trang.dir() == Sort.Direction.ASC) ? "ASC" : "DESC";
		String sql = "SELECT c.loai, c.khoa_ip, c.khoa_tam_den " + HOP + " " + dk.where() + " ORDER BY c.khoa_tam_den "
				+ huong + ", c.khoa_ip COLLATE \"C\" ASC, c.loai ASC LIMIT :size OFFSET :offset";
		return this.jdbc.sql(sql)
			.params(dk.params())
			.param("size", trang.size())
			.param("offset", trang.offset())
			.query((rs, rowNum) -> new DongChanIp(LoaiChanIp.valueOf(rs.getString("loai")), rs.getString("khoa_ip"),
					rs.getObject("khoa_tam_den", OffsetDateTime.class).toInstant()))
			.list();
	}

	private record DieuKien(String where, Map<String, Object> params) {

		static DieuKien tu(BoLocChanIp boLoc, Instant now) {
			List<String> dieuKien = new ArrayList<>();
			Map<String, Object> params = new LinkedHashMap<>();
			dieuKien.add("c.khoa_tam_den > CAST(:now AS timestamptz)");
			params.put("now", CauGiuLuot.utc(now));
			DieuKienBoLocIp.them(boLoc, dieuKien, params);
			return new DieuKien("WHERE " + String.join(" AND ", dieuKien), params);
		}

	}

}
