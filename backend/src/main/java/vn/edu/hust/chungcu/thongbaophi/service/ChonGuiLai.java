package vn.edu.hust.chungcu.thongbaophi.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.thongbaophi.repository.PhatHanhQuery;

/**
 * Chọn các thông báo gửi lại theo lô (spec 0026, AC-15): thông báo kỳ của lô ở trạng thái
 * {@code 'Gửi thông báo thất bại'}, không đang gửi, và căn có người nhận vào ngày đó. Một
 * lớp chọn duy nhất để {@code publish/check} (AC-10) và gửi lại cho cùng một con số.
 */
@Component
class ChonGuiLai {

	/**
	 * @param guiDuoc thông báo sẽ được gửi lại
	 * @param nguoiNhan người nhận của từng căn trong {@code guiDuoc}
	 * @param soKhongNguoiNhan thông báo thất bại không đang gửi mà căn không có người
	 * nhận, được bỏ qua
	 */
	record LuaChon(List<PhatHanhQuery.ThatBai> guiDuoc, Map<String, List<String>> nguoiNhan, int soKhongNguoiNhan) {
	}

	private final PhatHanhQuery query;

	private final NguoiNhanThongBao nguoiNhan;

	ChonGuiLai(PhatHanhQuery query, NguoiNhanThongBao nguoiNhan) {
		this.query = query;
		this.nguoiNhan = nguoiNhan;
	}

	LuaChon chon(String ky, Collection<String> canLo, LocalDate homNay) {
		List<PhatHanhQuery.ThatBai> thatBai = this.query.thatBaiKhongDangGui(ky, canLo.toArray(String[]::new));
		Map<String, List<String>> nhan = this.nguoiNhan
			.cua(thatBai.stream().map(PhatHanhQuery.ThatBai::maCanHo).toList(), homNay);
		List<PhatHanhQuery.ThatBai> duoc = thatBai.stream().filter(t -> nhan.containsKey(t.maCanHo())).toList();
		return new LuaChon(duoc, nhan, thatBai.size() - duoc.size());
	}

}
