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
 */
public record KetQuaGiuLuot(Instant khoaCu, Boolean vuaKhoa, Instant lanSaiCu) {
}
