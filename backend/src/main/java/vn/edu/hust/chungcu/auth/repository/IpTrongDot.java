package vn.edu.hust.chungcu.auth.repository;

import java.time.Instant;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;

/**
 * Một thành viên của đợt gộp (spec 0041).
 *
 * @param soLan số lần lúc vào đợt; {@code null} ở mức "đã bị chặn"
 * @param mocLuc lúc bộ đếm tự về 0 (sắp bị chặn) hoặc lúc hết chặn (đã bị chặn)
 */
public record IpTrongDot(LoaiChanIp loai, String khoaIp, Integer soLan, Instant mocLuc) {
}
