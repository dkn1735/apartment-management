package vn.edu.hust.chungcu.auth.repository;

/**
 * Ba công tắc nhận cảnh báo IP của một Quản trị viên (spec 0036, 0040).
 */
public record TuyChonCanhBaoIp(boolean nhanSapChan, boolean nhanDaChan, boolean nhanTomTat) {
}
