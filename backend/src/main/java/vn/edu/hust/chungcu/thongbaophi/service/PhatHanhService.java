package vn.edu.hust.chungcu.thongbaophi.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;
import vn.edu.hust.chungcu.thongbaophi.dto.KetQuaPhatHanhResponse;
import vn.edu.hust.chungcu.thongbaophi.repository.KhoaTinhPhiRepository;
import vn.edu.hust.chungcu.thongbaophi.repository.PhatHanhGhi;
import vn.edu.hust.chungcu.thongbaophi.repository.PhatHanhQuery;
import vn.edu.hust.chungcu.thongbaophi.repository.ThuBaoPhiRepository;

/**
 * Phát hành hàng loạt bản nháp của một kỳ (spec 0026, AC-1 tới AC-9). Thứ tự kiểm: 403,
 * 400 (cả hai trước khi mở transaction), rồi trong transaction: khóa advisory dùng chung
 * với tính phí là câu SQL đầu tiên, đọc {@code homNay}, {@code bayGio}, 422 hạn đã qua,
 * chuyển trạng thái, chèn thư, nhật ký, sự kiện sau commit.
 */
@Service
public class PhatHanhService {

	private final CuTruDinhDanhService dinhDanh;

	private final CanHoCuTruService canHo;

	private final KhoaTinhPhiRepository khoa;

	private final PhatHanhQuery query;

	private final PhatHanhGhi ghi;

	private final ThuBaoPhiRepository thu;

	private final NguoiNhanThongBao nguoiNhan;

	private final NhatKyService nhatKy;

	private final ApplicationEventPublisher suKien;

	private final JsonMapper json;

	private final Clock clock;

	private final TransactionTemplate giaoDich;

	PhatHanhService(CuTruDinhDanhService dinhDanh, CanHoCuTruService canHo, KhoaTinhPhiRepository khoa,
			PhatHanhQuery query, PhatHanhGhi ghi, ThuBaoPhiRepository thu, NguoiNhanThongBao nguoiNhan,
			NhatKyService nhatKy, ApplicationEventPublisher suKien, JsonMapper json, Clock clock,
			PlatformTransactionManager transactionManager) {
		this.dinhDanh = dinhDanh;
		this.canHo = canHo;
		this.khoa = khoa;
		this.query = query;
		this.ghi = ghi;
		this.thu = thu;
		this.nguoiNhan = nguoiNhan;
		this.nhatKy = nhatKy;
		this.suKien = suKien;
		this.json = json;
		this.clock = clock;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	/**
	 * @param body body thô của request; chưa được đọc ở controller để giữ thứ tự 403
	 * trước 400
	 */
	public KetQuaPhatHanhResponse phatHanh(PhamViTruyCap phamVi, byte[] body) {
		String maKeToan = this.dinhDanh.maKeToanCua(phamVi.maNguoiDung()).orElseThrow(ThongBaoPhiLoi::khongCoQuyen);
		NhapLieuPhatHanh.PhatHanh nhap = NhapLieuPhatHanh.phatHanh(this.json, body, ThoiDiem.cua(this.clock).homNay());
		return this.giaoDich.execute(status -> trongGiaoDich(phamVi, maKeToan, nhap));
	}

	private KetQuaPhatHanhResponse trongGiaoDich(PhamViTruyCap phamVi, String maKeToan,
			NhapLieuPhatHanh.PhatHanh nhap) {
		this.khoa.khoaDocQuyen();
		ThoiDiem t = ThoiDiem.cua(this.clock);
		String ky = nhap.lo().ky().toString();
		String maToaNha = nhap.lo().maToaNha();
		String[] canLo = this.canHo.maCanHoThuocBoLoc(phamVi.maToaNha(), maToaNha, null).toArray(String[]::new);
		PhatHanhQuery.TomTatBanNhap banNhap = this.query.tomTatBanNhap(ky, canLo, t.homNay());
		if (banNhap.soBanNhap() == 0) {
			return new KetQuaPhatHanhResponse(ky, maToaNha, nhap.hanThanhToan(), null, 0, 0, 0, BigDecimal.ZERO);
		}
		if (nhap.hanThanhToan() == null && banNhap.soHanDaQua() > 0) {
			throw ThongBaoPhiLoi.hanDaQua(banNhap.soHanDaQua(), banNhap.hanSomNhat());
		}
		List<PhatHanhGhi.DaPhatHanh> daPhatHanh = this.ghi.phatHanh(ky, canLo, t.homNay(), t.bayGio(), maKeToan,
				nhap.hanThanhToan());
		if (daPhatHanh.isEmpty()) {
			return new KetQuaPhatHanhResponse(ky, maToaNha, nhap.hanThanhToan(), null, 0, 0, 0, BigDecimal.ZERO);
		}
		Map<String, List<String>> nhan = this.nguoiNhan
			.cua(daPhatHanh.stream().map(PhatHanhGhi.DaPhatHanh::maCanHo).toList(), t.homNay());
		List<ThuBaoPhiRepository.ThuMoi> thuMoi = new ArrayList<>();
		List<String> khongNguoiNhan = new ArrayList<>();
		BigDecimal tong = BigDecimal.ZERO;
		for (PhatHanhGhi.DaPhatHanh d : daPhatHanh) {
			tong = tong.add(d.tong());
			List<String> cuDan = nhan.get(d.maCanHo());
			if (cuDan == null) {
				khongNguoiNhan.add(d.maThongBaoPhi());
			}
			else {
				cuDan.forEach(ma -> thuMoi.add(new ThuBaoPhiRepository.ThuMoi(d.maThongBaoPhi(), ma, 1)));
			}
		}
		this.thu.chen(thuMoi, t.bayGio());
		this.ghi.doiSangGuiThatBai(khongNguoiNhan);
		int soPhatHanh = daPhatHanh.size();
		this.nhatKy.ghi(
				new SuKienNhatKy(LoaiThaoTac.THONGBAOPHI_PHAT_HANH, phamVi.maNguoiDung(), DoiTuongTacDong.kyTinhPhi(ky),
						new ChiTietPhatHanh(ky, maToaNha,
								(nhap.hanThanhToan() == null) ? null : nhap.hanThanhToan().toString(), soPhatHanh,
								khongNguoiNhan.size(), thuMoi.size(), tong.longValueExact())));
		if (!thuMoi.isEmpty()) {
			this.suKien.publishEvent(new ThuBaoPhiCanGui());
		}
		return new KetQuaPhatHanhResponse(ky, maToaNha, nhap.hanThanhToan(), t.bayGio(), soPhatHanh,
				khongNguoiNhan.size(), thuMoi.size(), tong);
	}

}
