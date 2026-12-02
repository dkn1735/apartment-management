package vn.edu.hust.chungcu.phuongtien.repository;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Xe tính phí của một kỳ theo bảng lịch sử trạng thái (spec 0024, AC-6, AC-17): một xe
 * tính phí khi có ít nhất một ngày trong kỳ mà trạng thái vào ngày đó là
 * {@code 'Đang hoạt
 * động'}, tức là trạng thái vào ngày đầu kỳ hoặc một dòng {@code 'Đang hoạt động'} có
 * {@code tu_ngay} trong kỳ và là dòng cuối của ngày đó.
 */
@Repository
public class XeTinhPhiQuery {

	private final JdbcClient jdbc;

	public XeTinhPhiQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Mã căn sang số xe theo loại.
	 * @param maCanHo khác rỗng; phải là {@code String[]} để dùng với {@code ANY}
	 */
	public Map<String, Map<String, Integer>> theoKy(LocalDate dauKy, LocalDate cuoiKy, String[] maCanHo) {
		Map<String, Map<String, Integer>> ketQua = new HashMap<>();
		RowCallbackHandler doc = (rs) -> ketQua.computeIfAbsent(rs.getString("ma_can_ho"), k -> new HashMap<>())
			.put(rs.getString("loai_phuong_tien"), rs.getInt("so_xe"));
		this.jdbc.sql("""
				SELECT p.ma_can_ho, p.loai_phuong_tien, count(*) AS so_xe
				FROM phuong_tien p
				WHERE p.ma_can_ho = ANY(:ma) AND p.ma_phuong_tien IN (
				    SELECT x.ma_phuong_tien FROM (
				        SELECT DISTINCT ON (h.ma_phuong_tien) h.ma_phuong_tien, h.trang_thai
				        FROM lich_su_trang_thai_phuong_tien h
				        JOIN phuong_tien q ON q.ma_phuong_tien = h.ma_phuong_tien
				        WHERE q.ma_can_ho = ANY(:ma) AND h.tu_ngay <= :dau
				        ORDER BY h.ma_phuong_tien, h.tu_ngay DESC, h.ghi_luc DESC, h.ma_lich_su DESC) x
				    WHERE x.trang_thai = 'Đang hoạt động'
				    UNION
				    SELECT h.ma_phuong_tien FROM lich_su_trang_thai_phuong_tien h
				    WHERE h.trang_thai = 'Đang hoạt động' AND h.tu_ngay BETWEEN :dau AND :cuoi
				      AND NOT EXISTS (
				        SELECT 1 FROM lich_su_trang_thai_phuong_tien h2
				        WHERE h2.ma_phuong_tien = h.ma_phuong_tien AND h2.tu_ngay = h.tu_ngay
				          AND (h2.ghi_luc, h2.ma_lich_su) > (h.ghi_luc, h.ma_lich_su)))
				GROUP BY p.ma_can_ho, p.loai_phuong_tien""")
			.param("ma", maCanHo)
			.param("dau", dauKy)
			.param("cuoi", cuoiKy)
			.query(doc);
		return ketQua;
	}

}
