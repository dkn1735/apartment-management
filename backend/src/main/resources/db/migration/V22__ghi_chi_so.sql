-- Ghi và sửa chỉ số hằng tháng (spec 0018, AC-1). Ba dòng seed đã có đều qua các CHECK mới.
ALTER TABLE bang_ghi_chi_so
    ADD COLUMN tang_bat_thuong BOOLEAN DEFAULT false NOT NULL,
    ADD COLUMN ma_nguoi_sua VARCHAR(30) NULL,
    ADD COLUMN sua_luc TIMESTAMPTZ NULL;

ALTER TABLE bang_ghi_chi_so
    ADD CONSTRAINT fk_bgcs_nguoi_sua FOREIGN KEY (ma_nguoi_sua) REFERENCES nguoi_dung_he_thong (ma_nguoi_dung),
    ADD CONSTRAINT chk_bgcs_da_ghi_nhan CHECK (trang_thai_ghi <> 'Đã ghi nhận'
        OR (chi_so_hien_tai IS NOT NULL AND luong_tieu_thu = chi_so_hien_tai - chi_so_ky_truoc)),
    ADD CONSTRAINT chk_bgcs_cho_xac_minh CHECK (trang_thai_ghi <> 'Chờ xác minh ngoại lệ'
        OR luong_tieu_thu IS NULL),
    ADD CONSTRAINT chk_bgcs_dong_ho_loi CHECK (trang_thai_ghi <> 'Chưa ghi nhận/Đồng hồ lỗi'
        OR (chi_so_hien_tai IS NULL AND luong_tieu_thu IS NULL)),
    ADD CONSTRAINT chk_bgcs_tang_bat_thuong CHECK (NOT tang_bat_thuong OR trang_thai_ghi = 'Đã ghi nhận'),
    ADD CONSTRAINT chk_bgcs_ghi_chu CHECK ((trang_thai_ghi <> 'Chờ xác minh ngoại lệ' AND NOT tang_bat_thuong)
        OR ghi_chu_bat_thuong IS NOT NULL),
    ADD CONSTRAINT chk_bgcs_sua CHECK ((ma_nguoi_sua IS NULL) = (sua_luc IS NULL));

CREATE INDEX idx_bang_ghi_chi_so_ma_nguoi_sua ON bang_ghi_chi_so (ma_nguoi_sua);
