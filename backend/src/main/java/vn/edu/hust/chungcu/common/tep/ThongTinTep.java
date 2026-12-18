package vn.edu.hust.chungcu.common.tep;

/**
 * Thông tin hiển thị của một tệp trong kho (spec 0039, AC-4).
 *
 * @param tenGoc tên đã làm sạch lúc tải lên; có thể null
 */
public record ThongTinTep(String maTep, String tenGoc, String loaiNoiDung, long dungLuongByte) {
}
