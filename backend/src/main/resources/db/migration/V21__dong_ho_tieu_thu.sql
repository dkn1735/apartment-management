-- Danh mục và quản lý đồng hồ (spec 0017, AC-1). Trạng thái chỉ còn đang dùng hoặc đã ngừng;
-- "đã ghi hay chưa" tính lúc đọc từ bang_ghi_chi_so. Bảng chưa có dòng nào ở mọi môi trường
-- nên cột NOT NULL thêm thẳng.
ALTER TABLE dong_ho_tieu_thu
    ADD COLUMN so_seri VARCHAR(50) NULL,
    ADD COLUMN chi_so_ban_dau NUMERIC(12,2) NOT NULL,
    ADD COLUMN ngay_lap_dat DATE NOT NULL,
    ADD COLUMN chi_so_cuoi NUMERIC(12,2) NULL,
    ADD COLUMN ngay_ngung DATE NULL,
    ADD COLUMN ly_do_ngung VARCHAR(500) NULL,
    ADD COLUMN ma_dong_ho_thay_cho VARCHAR(30) NULL,
    ADD COLUMN ma_nvbql_cap_nhat VARCHAR(30) NULL,
    ADD COLUMN tao_luc TIMESTAMPTZ DEFAULT now() NOT NULL,
    ADD COLUMN cap_nhat_luc TIMESTAMPTZ DEFAULT now() NOT NULL;

ALTER TABLE dong_ho_tieu_thu
    DROP CONSTRAINT chk_dongho_trangthai,
    ADD CONSTRAINT chk_dongho_trangthai CHECK (trang_thai_dong_ho IN ('Đang hoạt động', 'Ngừng sử dụng')),
    ADD CONSTRAINT chk_dongho_so_seri CHECK (so_seri ~ '^[A-Z0-9./-]{1,50}$'),
    ADD CONSTRAINT chk_dongho_chi_so_ban_dau CHECK (chi_so_ban_dau >= 0),
    ADD CONSTRAINT chk_dongho_chi_so_cuoi CHECK (chi_so_cuoi >= 0),
    ADD CONSTRAINT chk_dongho_ngay_ngung CHECK (ngay_ngung >= ngay_lap_dat),
    ADD CONSTRAINT chk_dongho_ngung CHECK (
        (trang_thai_dong_ho = 'Đang hoạt động'
            AND ngay_ngung IS NULL AND ly_do_ngung IS NULL AND chi_so_cuoi IS NULL)
        OR (trang_thai_dong_ho = 'Ngừng sử dụng' AND ngay_ngung IS NOT NULL AND ly_do_ngung IS NOT NULL)),
    ADD CONSTRAINT fk_dongho_thay_cho FOREIGN KEY (ma_dong_ho_thay_cho) REFERENCES dong_ho_tieu_thu (ma_dong_ho),
    ADD CONSTRAINT uq_dong_ho_thay_cho UNIQUE (ma_dong_ho_thay_cho),
    ADD CONSTRAINT fk_dongho_nvbql_cap_nhat FOREIGN KEY (ma_nvbql_cap_nhat) REFERENCES nhan_vien_bql (ma_nv);

CREATE INDEX idx_dongho_nvbql_cap_nhat ON dong_ho_tieu_thu (ma_nvbql_cap_nhat);

CREATE UNIQUE INDEX uq_dong_ho_can_ho_loai_hoat_dong ON dong_ho_tieu_thu (ma_can_ho, loai_dong_ho)
    WHERE ma_can_ho IS NOT NULL AND trang_thai_dong_ho = 'Đang hoạt động';

CREATE UNIQUE INDEX uq_dong_ho_so_seri_hoat_dong ON dong_ho_tieu_thu (so_seri)
    WHERE so_seri IS NOT NULL AND trang_thai_dong_ho = 'Đang hoạt động';
