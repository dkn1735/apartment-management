package vn.edu.hust.chungcu.auth.repository;

import java.time.Duration;

/** Ngưỡng và cửa sổ đếm của một loại, đầu vào của {@link DemIpQuery}. */
public record GioiHanLoai(int nguong, Duration thoiGian) {
}
