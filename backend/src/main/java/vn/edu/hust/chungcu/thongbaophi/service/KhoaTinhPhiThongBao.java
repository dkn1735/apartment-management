package vn.edu.hust.chungcu.thongbaophi.service;

import java.time.YearMonth;
import java.util.Collection;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.chiso.service.KhoaTinhPhi;
import vn.edu.hust.chungcu.thongbaophi.repository.KhoaTinhPhiRepository;

/**
 * Cài cổng {@link KhoaTinhPhi} của {@code chiso} (spec 0024, AC-18). Chỉ phụ thuộc
 * repository của phân hệ này nên không tạo vòng bean với {@code chiso}.
 */
@Component
class KhoaTinhPhiThongBao implements KhoaTinhPhi {

	private final KhoaTinhPhiRepository repository;

	KhoaTinhPhiThongBao(KhoaTinhPhiRepository repository) {
		this.repository = repository;
	}

	@Override
	public void giuKhoaChung() {
		this.repository.khoaChung();
	}

	@Override
	public boolean banGhiDaTinhPhi(Collection<String> maBanGhi) {
		return this.repository.banGhiDaTinhPhi(maBanGhi.toArray(String[]::new));
	}

	@Override
	public boolean doanNgungDaTinhPhi(String maDongHo) {
		return this.repository.doanNgungDaTinhPhi(maDongHo);
	}

	@Override
	public boolean canHoDaCoThongBao(String maCanHo, YearMonth ky) {
		return this.repository.canHoDaCoThongBao(maCanHo, ky.toString());
	}

}
