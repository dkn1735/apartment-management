package vn.edu.hust.chungcu.auth.repository;

import java.time.Instant;

/** Đợt gộp chưa đóng mà đã tới {@code het_luc}, job cần đóng (spec 0041). */
public record DotDenHan(String ma, MucCanhBaoIp muc, Instant moLuc, Instant hetLuc) {
}
