-- Spec 0023: biểu phí dịch vụ. Mỗi dòng là một phiên bản giá của một khoản, hiệu lực từ ngày 1
-- của một tháng; điện, nước tính theo bậc lũy tiến ở bảng con bac_gia_bieu_phi.

-- Bảng chưa có code ghi nên phải trống; không chuyển dữ liệu cũ (tạo lại DB dev nếu có dòng).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM bieu_phi_dich_vu) THEN
        RAISE EXCEPTION 'V26 yêu cầu bảng bieu_phi_dich_vu trống; hãy tạo lại cơ sở dữ liệu dev';
    END IF;
END
$$;

ALTER TABLE bieu_phi_dich_vu DROP CONSTRAINT chk_bieuphi_dongia;
ALTER TABLE bieu_phi_dich_vu DROP CONSTRAINT chk_bieuphi_trangthai;

ALTER TABLE bieu_phi_dich_vu ALTER COLUMN trang_thai_hieu_luc SET DEFAULT 'Đã ban hành';
ALTER TABLE bieu_phi_dich_vu ALTER COLUMN don_gia_dinh_muc DROP NOT NULL;

ALTER TABLE bieu_phi_dich_vu
    ADD COLUMN loai_phuong_tien VARCHAR(40) NULL,
    ADD COLUMN can_cu VARCHAR(500) NULL,
    ADD COLUMN ban_hanh_luc TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN ly_do_huy VARCHAR(500) NULL,
    ADD COLUMN huy_luc TIMESTAMPTZ NULL,
    ADD COLUMN ma_ke_toan_huy VARCHAR(30) NULL;

ALTER TABLE bieu_phi_dich_vu
    ADD CONSTRAINT chk_bieu_phi_trang_thai CHECK (trang_thai_hieu_luc IN ('Đã ban hành', 'Đã hủy')),
    ADD CONSTRAINT chk_bieu_phi_loai_dich_vu CHECK (loai_dich_vu IN ('Phí quản lý', 'Gửi xe', 'Điện', 'Nước')),
    ADD CONSTRAINT chk_bieu_phi_loai_phuong_tien CHECK (
        (loai_dich_vu = 'Gửi xe') = (loai_phuong_tien IS NOT NULL)
        AND (loai_phuong_tien IS NULL OR loai_phuong_tien IN ('Ô tô', 'Xe máy', 'Xe máy điện', 'Xe đạp'))),
    ADD CONSTRAINT chk_bieu_phi_don_gia CHECK (
        (loai_dich_vu IN ('Điện', 'Nước')) = (don_gia_dinh_muc IS NULL)
        AND (don_gia_dinh_muc IS NULL
             OR (don_gia_dinh_muc BETWEEN 0 AND 10000000 AND don_gia_dinh_muc = trunc(don_gia_dinh_muc)))),
    ADD CONSTRAINT chk_bieu_phi_don_vi_tinh CHECK (
        don_vi_tinh = CASE loai_dich_vu WHEN 'Phí quản lý' THEN 'm²' WHEN 'Gửi xe' THEN 'xe'
                                        WHEN 'Điện' THEN 'kWh' WHEN 'Nước' THEN 'm³' END),
    ADD CONSTRAINT chk_bieu_phi_ngay_dau_thang CHECK (EXTRACT(DAY FROM ngay_hieu_luc) = 1),
    ADD CONSTRAINT fk_bieu_phi_ke_toan_huy FOREIGN KEY (ma_ke_toan_huy) REFERENCES ke_toan (ma_nv),
    ADD CONSTRAINT chk_bieu_phi_huy CHECK (
        (trang_thai_hieu_luc = 'Đã ban hành'
            AND ly_do_huy IS NULL AND huy_luc IS NULL AND ma_ke_toan_huy IS NULL)
        OR (trang_thai_hieu_luc = 'Đã hủy'
            AND ly_do_huy IS NOT NULL AND huy_luc IS NOT NULL AND ma_ke_toan_huy IS NOT NULL));

CREATE INDEX idx_bieu_phi_dich_vu_ma_ke_toan_huy ON bieu_phi_dich_vu (ma_ke_toan_huy);

-- Mỗi khoản chỉ một bản còn hiệu lực pháp lý cho mỗi ngày; NULLS NOT DISTINCT để khoản không có
-- loại phương tiện (phí quản lý, điện, nước) cũng bị chặn trùng. Index này phục vụ cả truy vấn
-- "phiên bản áp dụng tại một ngày".
CREATE UNIQUE INDEX uq_bieu_phi_khoan_ngay
    ON bieu_phi_dich_vu (loai_dich_vu, loai_phuong_tien, ngay_hieu_luc) NULLS NOT DISTINCT
    WHERE trang_thai_hieu_luc = 'Đã ban hành';

CREATE TABLE bac_gia_bieu_phi (
    ma_bieu_phi VARCHAR(30) NOT NULL,
    thu_tu SMALLINT NOT NULL,
    den_muc INTEGER NULL,
    don_gia NUMERIC(15,2) NOT NULL,
    CONSTRAINT pk_bac_gia_bieu_phi PRIMARY KEY (ma_bieu_phi, thu_tu),
    CONSTRAINT fk_bac_gia_bieu_phi_bieu_phi FOREIGN KEY (ma_bieu_phi)
        REFERENCES bieu_phi_dich_vu (ma_bieu_phi) ON DELETE RESTRICT,
    CONSTRAINT chk_bac_gia_thu_tu CHECK (thu_tu BETWEEN 1 AND 10),
    CONSTRAINT chk_bac_gia_den_muc CHECK (den_muc IS NULL OR den_muc BETWEEN 1 AND 100000),
    CONSTRAINT chk_bac_gia_don_gia CHECK (don_gia BETWEEN 0 AND 10000000 AND don_gia = trunc(don_gia))
);
