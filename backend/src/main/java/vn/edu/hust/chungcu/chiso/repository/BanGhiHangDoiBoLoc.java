package vn.edu.hust.chungcu.chiso.repository;

import java.util.Collection;
import java.util.List;

/**
 * Điều kiện của hàng đợi bản ghi. {@code maCanHo} và {@code maKhuVuc} đã thu theo phạm
 * vi, không đồng thời rỗng; trường {@code null} là không lọc.
 *
 * @param conLoi chỉ giữ bản ghi lỗi mới nhất của đồng hồ đang hoạt động
 */
public record BanGhiHangDoiBoLoc(Collection<String> maCanHo, Collection<String> maKhuVuc, String loaiDongHo,
		List<String> trangThaiGhi, String kyGhiChiSo, boolean conLoi, String q) {
}
