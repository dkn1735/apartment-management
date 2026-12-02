package vn.edu.hust.chungcu.bieuphi.service;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.bieuphi.dto.PhienBanBieuPhiResponse;
import vn.edu.hust.chungcu.bieuphi.repository.BacGiaDong;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiDong;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiGhi;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiQuery;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Hủy một phiên bản biểu phí chưa bị khóa (spec 0023, AC-8, AC-9). Thứ tự: 403, 400, 404,
 * khóa dòng, đọc giờ, 409. Giờ chỉ được đọc sau khi đã khóa dòng, để một lệnh phải chờ
 * khóa qua nửa đêm ngày 1 dùng đúng tháng mới.
 */
@Service
public class HuyBieuPhiService {

	private final CuTruDinhDanhService dinhDanh;

	private final BieuPhiQuery query;

	private final BieuPhiGhi ghi;

	private final HienThiBieuPhi hienThi;

	private final NhatKyService nhatKy;

	private final JsonMapper json;

	private final Clock clock;

	HuyBieuPhiService(CuTruDinhDanhService dinhDanh, BieuPhiQuery query, BieuPhiGhi ghi, HienThiBieuPhi hienThi,
			NhatKyService nhatKy, JsonMapper json, Clock clock) {
		this.dinhDanh = dinhDanh;
		this.query = query;
		this.ghi = ghi;
		this.hienThi = hienThi;
		this.nhatKy = nhatKy;
		this.json = json;
		this.clock = clock;
	}

	/**
	 * @param body body thô của request; chưa được đọc ở controller để giữ thứ tự 403
	 * trước 400
	 */
	@Transactional
	public PhienBanBieuPhiResponse huy(PhamViTruyCap phamVi, String tariffId, byte[] body) {
		String maKeToan = this.dinhDanh.maKeToanCua(phamVi.maNguoiDung()).orElseThrow(BieuPhiLoi::khongCoQuyen);
		String lyDo = NhapLieuBieuPhi.lyDoHuy(NhapLieuBieuPhi.docObject(this.json, body));
		String ma = NhapLieuBieuPhi.maBieuPhi(tariffId);
		BieuPhiDong dong = (ma != null) ? this.query.khoaDong(ma).orElse(null) : null;
		if (dong == null) {
			throw BieuPhiLoi.khongThay();
		}
		ThoiDiem t = ThoiDiem.cua(this.clock);
		if (BieuPhiDong.DA_HUY.equals(dong.trangThaiHieuLuc())) {
			throw BieuPhiLoi.daHuy();
		}
		if (dong.ngayHieuLuc().isBefore(t.thangHienTai().atDay(1))) {
			throw BieuPhiLoi.daKhoa();
		}
		this.ghi.huy(ma, lyDo, maKeToan, t.bayGio());
		String khoan = HienThiBieuPhi.khoanCua(dong).name();
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.BIEUPHI_HUY, phamVi.maNguoiDung(), DoiTuongTacDong.bieuPhi(ma),
				ChiTietBieuPhi.huy(khoan, dong.ngayHieuLuc().toString().substring(0, 7), lyDo)));
		BieuPhiDong daHuy = new BieuPhiDong(ma, dong.loaiDichVu(), dong.loaiPhuongTien(), dong.tenBieuPhi(),
				dong.donViTinh(), dong.ngayHieuLuc(), dong.donGia(), dong.canCu(), BieuPhiDong.DA_HUY,
				dong.banHanhLuc(), dong.maKeToanBanHanh(), lyDo, t.bayGio(), maKeToan);
		List<BacGiaDong> bac = this.query.bacTheoMa(HienThiBieuPhi.maCoBac(List.of(daHuy))).getOrDefault(ma, List.of());
		return this.hienThi.dung(daHuy, bac, this.hienThi.nguCanh(phamVi, t, Set.of(), List.of(daHuy)));
	}

}
