package vn.edu.hust.chungcu.hotro.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.auth.service.NhanVienToaNhaService;
import vn.edu.hust.chungcu.hotro.dto.ChiTietPhieuHoTro;
import vn.edu.hust.chungcu.hotro.dto.GuiPhieuHoTroRequest;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroGhi;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroQuery;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroQuery.PhamViPhieu;

/**
 * Cư dân gửi phiếu cho căn mình (spec 0038, AC-1 đến AC-4). Thứ tự: 400 đầu vào, 404 phạm
 * vi, ghi phiếu, gắn tệp đính kèm (422, spec 0039) cùng dòng lịch sử đầu trong một
 * transaction. Người nhận email tìm trong transaction; email chỉ gửi sau commit.
 */
@Service
public class GuiPhieuHoTroService {

	private static final Logger log = LoggerFactory.getLogger(GuiPhieuHoTroService.class);

	private final CuTruDinhDanhService dinhDanh;

	private final NhanVienToaNhaService nhanVienToaNha;

	private final PhieuHoTroGhi ghi;

	private final PhieuHoTroQuery query;

	private final TepDinhKemPhieuService tepDinhKem;

	private final ApplicationEventPublisher suKien;

	private final Clock clock;

	public GuiPhieuHoTroService(CuTruDinhDanhService dinhDanh, NhanVienToaNhaService nhanVienToaNha, PhieuHoTroGhi ghi,
			PhieuHoTroQuery query, TepDinhKemPhieuService tepDinhKem, ApplicationEventPublisher suKien, Clock clock) {
		this.dinhDanh = dinhDanh;
		this.nhanVienToaNha = nhanVienToaNha;
		this.ghi = ghi;
		this.query = query;
		this.tepDinhKem = tepDinhKem;
		this.suKien = suKien;
		this.clock = clock;
	}

	@Transactional
	public ChiTietPhieuHoTro gui(PhamViTruyCap phamVi, GuiPhieuHoTroRequest request) {
		NhapLieuPhieuHoTro.GuiPhieu nhap = NhapLieuPhieuHoTro.guiPhieu(request);
		phamVi.yeuCauCanHo(nhap.maCanHo());
		String maCuDan = this.dinhDanh.maCuDanCua(phamVi.maNguoiDung()).orElseThrow(PhieuHoTroLoi::khongThay);
		Instant bayGio = Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS);
		String maTicket = this.ghi.them(
				new PhieuHoTroGhi.Moi(maCuDan, nhap.maCanHo(), nhap.phanLoaiSuCo(), nhap.tieuDe(), nhap.moTaChiTiet(),
						nhap.viTri(), GiaTriPhieuHoTro.CHO_TIEP_NHAN, GiaTriPhieuHoTro.UU_TIEN_MAC_DINH),
				bayGio, phamVi.maNguoiDung());
		this.tepDinhKem.ganVaNoi(maTicket, nhap.maTepDinhKem(), phamVi.maNguoiDung());
		ChiTietPhieuHoTro chiTiet = this.query.chiTiet(maTicket, new PhamViPhieu(List.of(nhap.maCanHo()), List.of()))
			.map(this.tepDinhKem::kemTep)
			.orElseThrow(() -> new IllegalStateException("Phiếu vừa ghi không đọc lại được: " + maTicket));
		baoBanQuanLy(chiTiet);
		return chiTiet;
	}

	private void baoBanQuanLy(ChiTietPhieuHoTro phieu) {
		List<String> nguoiNhan = this.nhanVienToaNha.emailBqlHoatDongCuaToa(phieu.maToaNha());
		if (nguoiNhan.isEmpty()) {
			log.warn("Tòa chưa có BQL đang hoạt động để báo phiếu mới: maTicket={}, maToaNha={}", phieu.maTicket(),
					phieu.maToaNha());
			return;
		}
		this.suKien.publishEvent(new PhieuHoTroDaGui(phieu.maTicket(), phieu.maCanHo(), phieu.phanLoaiSuCo(),
				phieu.tieuDe(), phieu.thoiGianGui(), nguoiNhan));
	}

}
