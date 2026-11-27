package vn.edu.hust.chungcu.chiso.repository;

import java.util.Collection;
import java.util.List;

/**
 * Điều kiện của danh sách đồng hồ. {@code maCanHo} và {@code maKhuVuc} đã thu theo phạm
 * vi, không đồng thời rỗng; trường {@code null} là không lọc.
 *
 * @param trangThaiGhi trạng thái bản ghi của kỳ cần khớp, {@code ""} là chưa có bản ghi;
 * khác {@code null} thì chỉ xét đồng hồ đang hoạt động
 */
public record DongHoBoLoc(Collection<String> maCanHo, Collection<String> maKhuVuc, String loaiDongHo,
		List<String> trangThaiDongHo, String trangThaiGhi, String q) {
}
