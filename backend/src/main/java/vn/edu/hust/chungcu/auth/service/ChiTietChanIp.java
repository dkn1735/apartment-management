package vn.edu.hust.chungcu.auth.service;

import java.time.Instant;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/**
 * Chi tiết nhật ký khi một IP vừa bị chặn đăng nhập (spec 0030, AC-10). Không chứa định
 * danh, hash của định danh hay mật khẩu.
 */
public record ChiTietChanIp(String khoaIp, Instant chanDen) implements ChiTietNhatKy {
}
