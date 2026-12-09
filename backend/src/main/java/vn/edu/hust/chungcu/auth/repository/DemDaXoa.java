package vn.edu.hust.chungcu.auth.repository;

import java.time.Instant;

/** Giá trị của dòng bộ đếm vừa xóa (spec 0034, AC-1). */
public record DemDaXoa(int soLan, Instant lanCuoi) {
}
