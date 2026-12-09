package vn.edu.hust.chungcu.auth.service;

import java.time.Instant;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/** Chi tiết nhật ký khi Quản trị viên xóa bộ đếm của một IP (spec 0034, AC-6). */
public record ChiTietXoaDemIp(String khoaIp, int soLan, int nguong, Instant lanCuoi) implements ChiTietNhatKy {
}
