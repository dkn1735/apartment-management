package vn.edu.hust.chungcu.thongbaophi.service;

import java.text.Normalizer;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.canho.service.ViTriLapService;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;
import vn.edu.hust.chungcu.thongbaophi.dto.KetQuaGuiLaiMotResponse;
import vn.edu.hust.chungcu.thongbaophi.dto.KetQuaGuiLaiResponse;
import vn.edu.hust.chungcu.thongbaophi.repository.KhoaTinhPhiRepository;
import vn.edu.hust.chungcu.thongbaophi.repository.PhatHanhQuery;
import vn.edu.hust.chungcu.thongbaophi.repository.ThongBaoPhiQuery;
import vn.edu.hust.chungcu.thongbaophi.repository.ThuBaoPhiRepository;

/**
 * Gửi lại thông báo phí theo lô hoặc từng thông báo (spec 0026, AC-15, AC-16). Cả hai giữ
 * khóa dùng chung với tính phí và phát hiện sau commit, tạo thư mới với {@code lan_gui}
 * kế tiếp. Trạng thái thông báo không đổi ở đây; tác vụ gửi suy ra khi gửi xong (AC-13).
 */
@Service
public class GuiLaiService {

	private static final Pattern MA = Pattern.compile("^TBP[0-9]{8}$");

	private final CuTruDinhDanhService dinhDanh;

	private final CanHoCuTruService canHo;

	private final ViTriLapService viTriLap;

	private final KhoaTinhPhiRepository khoa;

	private final ThongBaoPhiQuery tbpQuery;

	private final PhatHanhQuery query;

	private final ThuBaoPhiRepository thu;

	private final NguoiNhanThongBao nguoiNhan;

	private final ChonGuiLai chonGuiLai;

	private final NhatKyService nhatKy;

	private final ApplicationEventPublisher suKien;

	private final JsonMapper json;

	private final Clock clock;

	private final TransactionTemplate giaoDich;

	GuiLaiService(CuTruDinhDanhService dinhDanh, CanHoCuTruService canHo, ViTriLapService viTriLap,
			KhoaTinhPhiRepository khoa, ThongBaoPhiQuery tbpQuery, PhatHanhQuery query, ThuBaoPhiRepository thu,
			NguoiNhanThongBao nguoiNhan, ChonGuiLai chonGuiLai, NhatKyService nhatKy, ApplicationEventPublisher suKien,
			JsonMapper json, Clock clock, PlatformTransactionManager transactionManager) {
		this.dinhDanh = dinhDanh;
		this.canHo = canHo;
		this.viTriLap = viTriLap;
		this.khoa = khoa;
		this.tbpQuery = tbpQuery;
		this.query = query;
		this.thu = thu;
		this.nguoiNhan = nguoiNhan;
		this.chonGuiLai = chonGuiLai;
		this.nhatKy = nhatKy;
		this.suKien = suKien;
		this.json = json;
		this.clock = clock;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	/**
	 * Gửi lại mọi thông báo thất bại của lô (AC-15); body thô để giữ thứ tự 403 trước
	 * 400.
	 */
	public KetQuaGuiLaiResponse guiLaiTheoLo(PhamViTruyCap phamVi, byte[] body) {
		this.dinhDanh.maKeToanCua(phamVi.maNguoiDung()).orElseThrow(ThongBaoPhiLoi::khongCoQuyen);
		NhapLieuPhatHanh.Lo lo = NhapLieuPhatHanh.lo(this.json, body);
		return this.giaoDich.execute(status -> theoLoTrongGiaoDich(phamVi, lo));
	}

	/** Gửi lại một thông báo đã phát hành (AC-16). */
	public KetQuaGuiLaiMotResponse guiLaiMot(PhamViTruyCap phamVi, String maRaw) {
		this.dinhDanh.maKeToanCua(phamVi.maNguoiDung()).orElseThrow(ThongBaoPhiLoi::khongCoQuyen);
		String ma = Normalizer.normalize(maRaw, Normalizer.Form.NFC).strip().toUpperCase(Locale.ROOT);
		if (!MA.matcher(ma).matches()) {
			throw ThongBaoPhiLoi.khongThay();
		}
		return this.giaoDich.execute(status -> motTrongGiaoDich(phamVi, ma));
	}

	private KetQuaGuiLaiResponse theoLoTrongGiaoDich(PhamViTruyCap phamVi, NhapLieuPhatHanh.Lo lo) {
		this.khoa.khoaDocQuyen();
		ThoiDiem t = ThoiDiem.cua(this.clock);
		String ky = lo.ky().toString();
		List<String> canLo = List.copyOf(this.canHo.maCanHoThuocBoLoc(phamVi.maToaNha(), lo.maToaNha(), null));
		ChonGuiLai.LuaChon chon = this.chonGuiLai.chon(ky, canLo, t.homNay());
		if (chon.guiDuoc().isEmpty()) {
			return new KetQuaGuiLaiResponse(ky, lo.maToaNha(), 0, chon.soKhongNguoiNhan(), 0);
		}
		Map<String, Integer> lan = this.thu
			.lanGuiTiepTheo(chon.guiDuoc().stream().map(PhatHanhQuery.ThatBai::maThongBaoPhi).toList());
		List<ThuBaoPhiRepository.ThuMoi> thuMoi = new ArrayList<>();
		for (PhatHanhQuery.ThatBai d : chon.guiDuoc()) {
			chon.nguoiNhan()
				.get(d.maCanHo())
				.forEach(cuDan -> thuMoi
					.add(new ThuBaoPhiRepository.ThuMoi(d.maThongBaoPhi(), cuDan, lan.get(d.maThongBaoPhi()))));
		}
		this.thu.chen(thuMoi, t.bayGio());
		int soGuiLai = chon.guiDuoc().size();
		this.nhatKy
			.ghi(new SuKienNhatKy(LoaiThaoTac.THONGBAOPHI_GUI_LAI, phamVi.maNguoiDung(), DoiTuongTacDong.kyTinhPhi(ky),
					new ChiTietGuiLai(ky, lo.maToaNha(), soGuiLai, chon.soKhongNguoiNhan(), thuMoi.size())));
		this.suKien.publishEvent(new ThuBaoPhiCanGui());
		return new KetQuaGuiLaiResponse(ky, lo.maToaNha(), soGuiLai, chon.soKhongNguoiNhan(), thuMoi.size());
	}

	private KetQuaGuiLaiMotResponse motTrongGiaoDich(PhamViTruyCap phamVi, String ma) {
		this.khoa.khoaDocQuyen();
		ThoiDiem t = ThoiDiem.cua(this.clock);
		ThongBaoPhiQuery.Dong tbp = this.tbpQuery.cua(ma, t.homNay()).orElseThrow(ThongBaoPhiLoi::khongThay);
		String maToaNha = this.viTriLap.toaNhaCuaCanHo(List.of(tbp.maCanHo())).get(tbp.maCanHo());
		if (maToaNha == null || !phamVi.maToaNha().contains(maToaNha)) {
			throw ThongBaoPhiLoi.khongThay();
		}
		if ("Bản nháp".equals(tbp.trangThaiPhatHanh())) {
			throw ThongBaoPhiLoi.chuaPhatHanh();
		}
		if (this.thu.dangGui(ma)) {
			throw ThongBaoPhiLoi.dangGui();
		}
		List<String> nhan = this.nguoiNhan.cua(List.of(tbp.maCanHo()), t.homNay()).get(tbp.maCanHo());
		if (nhan == null) {
			throw ThongBaoPhiLoi.khongNguoiNhan();
		}
		int lanGui = this.thu.lanGuiTiepTheo(List.of(ma)).get(ma);
		this.thu.chen(nhan.stream().map(cuDan -> new ThuBaoPhiRepository.ThuMoi(ma, cuDan, lanGui)).toList(),
				t.bayGio());
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.THONGBAOPHI_GUI_LAI, phamVi.maNguoiDung(),
				DoiTuongTacDong.thongBaoPhi(ma), new ChiTietGuiLaiMot(lanGui, nhan.size())));
		this.suKien.publishEvent(new ThuBaoPhiCanGui());
		return new KetQuaGuiLaiMotResponse(ma, lanGui, nhan.size());
	}

}
