package vn.edu.hust.chungcu.bieuphi.repository;

/**
 * Một dòng {@code bac_gia_bieu_phi} (spec 0023, AC-2); {@code denMuc} null ở bậc cuối.
 */
public record BacGiaDong(String maBieuPhi, int thuTu, Integer denMuc, long donGia) {
}
