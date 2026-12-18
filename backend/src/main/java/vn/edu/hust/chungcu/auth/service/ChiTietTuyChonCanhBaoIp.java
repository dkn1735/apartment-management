package vn.edu.hust.chungcu.auth.service;

import vn.edu.hust.chungcu.auth.repository.TuyChonCanhBaoIp;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/** Chi tiết nhật ký đổi tùy chọn cảnh báo IP (spec 0036 AC-4, spec 0040 AC-6). */
public record ChiTietTuyChonCanhBaoIp(TuyChonCanhBaoIp truoc, TuyChonCanhBaoIp sau) implements ChiTietNhatKy {
}
