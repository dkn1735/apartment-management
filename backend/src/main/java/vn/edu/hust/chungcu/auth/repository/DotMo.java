package vn.edu.hust.chungcu.auth.repository;

/**
 * Đợt gộp đang mở của một mức (spec 0041).
 *
 * @param soThanhVien số IP đã vào đợt; 0 nghĩa là đợt chưa chiếm chỗ trong trần
 */
public record DotMo(String ma, int soThanhVien) {
}
