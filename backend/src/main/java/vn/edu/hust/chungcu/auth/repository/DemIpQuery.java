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
 * Danh sách IP đang đếm, gộp hai bảng bộ đếm (spec 0033). Một dòng đang đếm khi bộ đếm
 * lớn hơn 0, mốc lượt cuối còn trong cửa sổ (cùng phép so sánh với {@link CauGiuLuot}) và
 * không đang chặn. Chỉ đọc.
 */
@Repository
public class DemIpQuery {

	/** Tên sắp xếp của API sang biểu thức SQL; khóa cũng là danh sách trắng. */
	public static final Map<String, String> COT_SAP_XEP = Map.of("mucDo", "c.so_lan::numeric / c.nguong", "hetDemLuc",
			"c.het_dem_luc");

	private static final String HOP = """
			WITH gh(loai, nguong, giay) AS (VALUES
			  ('DANG_NHAP', CAST(:nguongDn AS integer), CAST(:giayDn AS integer)),
			  ('QUEN_MAT_KHAU', CAST(:nguongQmk AS integer), CAST(:giayQmk AS integer))
			), dem AS (
			  SELECT 'DANG_NHAP' AS loai, khoa_ip, so_lan_sai AS so_lan, lan_sai_cuoi_luc AS lan_cuoi, khoa_tam_den
			  FROM dang_nhap_sai_ip
			  UNION ALL
			  SELECT 'QUEN_MAT_KHAU', khoa_ip, so_yeu_cau, lan_cuoi_luc, khoa_tam_den
			  FROM yeu_cau_dat_lai_ip
			)
			""";

	private static final String TU = """
			FROM (
			  SELECT d.loai, d.khoa_ip, d.so_lan, gh.nguong, d.lan_cuoi,
			         d.lan_cuoi + gh.giay * interval '1 second' AS het_dem_luc, d.khoa_tam_den
			  FROM dem d JOIN gh ON gh.loai = d.loai
			) c""";

	private final JdbcClient jdbc;

	public DemIpQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public record DongDemIp(LoaiChanIp loai, String khoaIp, int soLan, int nguong, Instant lanCuoi, Instant hetDemLuc) {
	}

	public long dem(BoLocChanIp boLoc, Map<LoaiChanIp, GioiHanLoai> gioiHan, Instant now) {
		DieuKien dk = DieuKien.tu(boLoc, gioiHan, now);
		return this.jdbc.sql(HOP + "SELECT count(*) " + TU + " " + dk.where())
			.params(dk.params())
			.query(Long.class)
			.single();
	}

	/** Một trang; thứ tự phụ cố định để phân trang ổn định (AC-4). */
	public List<DongDemIp> danhSach(BoLocChanIp boLoc, Map<LoaiChanIp, GioiHanLoai> gioiHan, TrangYeuCau trang,
			Instant now) {
		DieuKien dk = DieuKien.tu(boLoc, gioiHan, now);
		String sql = HOP + "SELECT c.loai, c.khoa_ip, c.so_lan, c.nguong, c.lan_cuoi, c.het_dem_luc " + TU + " "
				+ dk.where() + " ORDER BY " + thuTu(trang) + " LIMIT :size OFFSET :offset";
		return this.jdbc.sql(sql)
			.params(dk.params())
			.param("size", trang.size())
			.param("offset", trang.offset())
			.query((rs, rowNum) -> new DongDemIp(LoaiChanIp.valueOf(rs.getString("loai")), rs.getString("khoa_ip"),
					rs.getInt("so_lan"), rs.getInt("nguong"),
					rs.getObject("lan_cuoi", OffsetDateTime.class).toInstant(),
					rs.getObject("het_dem_luc", OffsetDateTime.class).toInstant()))
			.list();
	}

	private static String thuTu(TrangYeuCau trang) {
		String huong = (trang.dir() == Sort.Direction.ASC) ? "ASC" : "DESC";
		String phu = "mucDo".equals(trang.sortField()) ? ", c.het_dem_luc DESC" : "";
		return COT_SAP_XEP.get(trang.sortField()) + " " + huong + phu + ", c.khoa_ip COLLATE \"C\" ASC, c.loai ASC";
	}

	private record DieuKien(String where, Map<String, Object> params) {

		static DieuKien tu(BoLocChanIp boLoc, Map<LoaiChanIp, GioiHanLoai> gioiHan, Instant now) {
			GioiHanLoai dangNhap = gioiHan.get(LoaiChanIp.DANG_NHAP);
			GioiHanLoai quenMatKhau = gioiHan.get(LoaiChanIp.QUEN_MAT_KHAU);
			Map<String, Object> params = new LinkedHashMap<>();
			params.put("nguongDn", dangNhap.nguong());
			params.put("giayDn", dangNhap.thoiGian().toSeconds());
			params.put("nguongQmk", quenMatKhau.nguong());
			params.put("giayQmk", quenMatKhau.thoiGian().toSeconds());
			params.put("now", CauGiuLuot.utc(now));
			List<String> dieuKien = new ArrayList<>();
			dieuKien.add("c.so_lan > 0");
			dieuKien.add("c.het_dem_luc > CAST(:now AS timestamptz)");
			dieuKien.add("(c.khoa_tam_den IS NULL OR c.khoa_tam_den <= CAST(:now AS timestamptz))");
			DieuKienBoLocIp.them(boLoc, dieuKien, params);
			return new DieuKien("WHERE " + String.join(" AND ", dieuKien), params);
		}

	}

}
