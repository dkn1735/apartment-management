package vn.edu.hust.chungcu.auth.repository;

import java.time.Instant;

/**
 * Kết quả của câu giữ lượt (spec 0009, mục Đọc kết quả).
 *
 * @param khoaCu {@code khoa_tam_den} trước lượt này
 * @param vuaKhoa {@code null} khi đang khóa (không cập nhật gì), {@code true} khi lượt
 * này đặt khóa, {@code false} khi là lượt thường
 * @param lanSaiCu {@code lan_sai_cuoi_luc} trước lượt này; spec 0030 dùng để hoàn lượt
 * IP, spec 0009 bỏ qua
 * @param demMoi bộ đếm ngay sau lượt này, {@code null} khi đang khóa
 * @param chuaCanhBao đợt đếm này chưa cảnh báo IP (spec 0035); luôn {@code false} với
 * bảng không có cột dấu, {@code null} khi đang khóa
 */
public record KetQuaGiuLuot(Instant khoaCu, Boolean vuaKhoa, Instant lanSaiCu, Integer demMoi, Boolean chuaCanhBao) {

	public KetQuaGiuLuot(Instant khoaCu, Boolean vuaKhoa, Instant lanSaiCu) {
		this(khoaCu, vuaKhoa, lanSaiCu, null, false);
	}

	/** Khóa cũ còn hiệu lực ở {@code now}. */
	boolean khoaCuSau(Instant now) {
		return this.khoaCu != null && this.khoaCu.isAfter(now);
	}

}
