package vn.edu.hust.chungcu.common.tep;

import org.springframework.core.io.Resource;

/**
 * Nội dung một tệp đã mở để trả cho client.
 *
 * @param duoi đuôi tên tệp theo loại nội dung, không có dấu chấm
 * @param noiDung luồng chỉ đọc được một lần; người trả response đóng nó
 */
public record NoiDungTep(String loaiNoiDung, String duoi, long dungLuongByte, Resource noiDung) {
}
