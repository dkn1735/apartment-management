-- Đồng hồ lỗi và xác minh ngoại lệ (spec 0019, AC-1).
-- CHECK cho qua khi biểu thức ra NULL, nên mọi so sánh trên cột có thể NULL dùng
-- IS NOT DISTINCT FROM hoặc kiểm IS NOT NULL trước.
ALTER TABLE bang_ghi_chi_so
    ADD COLUMN loai_su_co VARCHAR(30) NULL,
    ADD COLUMN ket_qua_xac_minh VARCHAR(20) NULL,
    ADD COLUMN loai_ngoai_le VARCHAR(30) NULL,
    ADD COLUMN gia_tri_quay_vong NUMERIC(13,2) NULL,
    ADD COLUMN chi_so_cuoi_cu NUMERIC(12,2) NULL,
    ADD COLUMN chi_so_dau_moi NUMERIC(12,2) NULL,
    ADD COLUMN ghi_chu_xac_minh TEXT NULL,
    ADD COLUMN xac_minh_luc TIMESTAMPTZ NULL;

-- Dòng lỗi có trước spec này (dữ liệu mẫu) chưa có loại sự cố
UPDATE bang_ghi_chi_so SET loai_su_co = 'Đồng hồ hỏng'
WHERE trang_thai_ghi = 'Chưa ghi nhận/Đồng hồ lỗi' AND loai_su_co IS NULL;

ALTER TABLE bang_ghi_chi_so
    DROP CONSTRAINT chk_bgcs_da_ghi_nhan,
    DROP CONSTRAINT chk_bgcs_dong_ho_loi;

ALTER TABLE bang_ghi_chi_so
    ADD CONSTRAINT chk_bgcs_da_ghi_nhan CHECK (trang_thai_ghi <> 'Đã ghi nhận'
        OR (chi_so_hien_tai IS NOT NULL AND luong_tieu_thu IS NOT NULL AND COALESCE(
            CASE COALESCE(loai_ngoai_le, 'Chấp nhận số đọc')
                WHEN 'Chấp nhận số đọc' THEN luong_tieu_thu = chi_so_hien_tai - chi_so_ky_truoc
                WHEN 'Quay vòng số' THEN luong_tieu_thu = gia_tri_quay_vong - chi_so_ky_truoc + chi_so_hien_tai
                WHEN 'Thay đồng hồ' THEN
                    luong_tieu_thu = (chi_so_cuoi_cu - chi_so_ky_truoc) + (chi_so_hien_tai - chi_so_dau_moi)
                WHEN 'Điều chỉnh' THEN true
            END, false))),
    ADD CONSTRAINT chk_bgcs_dong_ho_loi CHECK (trang_thai_ghi <> 'Chưa ghi nhận/Đồng hồ lỗi'
        OR (luong_tieu_thu IS NULL
            AND (chi_so_hien_tai IS NULL OR ket_qua_xac_minh IS NOT DISTINCT FROM 'Từ chối'))),
    ADD CONSTRAINT chk_bgcs_loai_su_co
        CHECK (loai_su_co IN ('Đồng hồ hỏng', 'Đứt niêm phong', 'Không tiếp cận được')),
    ADD CONSTRAINT chk_bgcs_ket_qua_gia_tri CHECK (ket_qua_xac_minh IN ('Đã duyệt', 'Từ chối')),
    ADD CONSTRAINT chk_bgcs_loai_ngoai_le_gia_tri
        CHECK (loai_ngoai_le IN ('Chấp nhận số đọc', 'Quay vòng số', 'Thay đồng hồ', 'Điều chỉnh')),
    ADD CONSTRAINT chk_bgcs_chi_so_cuoi_cu CHECK (chi_so_cuoi_cu >= 0),
    ADD CONSTRAINT chk_bgcs_chi_so_dau_moi CHECK (chi_so_dau_moi >= 0),
    ADD CONSTRAINT chk_bgcs_nguon_loi CHECK (trang_thai_ghi <> 'Chưa ghi nhận/Đồng hồ lỗi'
        OR loai_su_co IS NOT NULL OR ket_qua_xac_minh IS NOT DISTINCT FROM 'Từ chối'),
    ADD CONSTRAINT chk_bgcs_dut_niem_phong CHECK (loai_su_co IS DISTINCT FROM 'Đứt niêm phong'
        OR (chi_so_hien_tai IS NOT NULL AND (trang_thai_ghi <> 'Đã ghi nhận'
            OR ket_qua_xac_minh IS NOT DISTINCT FROM 'Đã duyệt'))),
    ADD CONSTRAINT chk_bgcs_su_co_khong_so CHECK (loai_su_co IS NULL
        OR loai_su_co NOT IN ('Đồng hồ hỏng', 'Không tiếp cận được')
        OR (trang_thai_ghi = 'Chưa ghi nhận/Đồng hồ lỗi' AND chi_so_hien_tai IS NULL)),
    ADD CONSTRAINT chk_bgcs_xac_minh_du
        CHECK (num_nulls(ket_qua_xac_minh, ma_nvbql_xac_minh, xac_minh_luc, ghi_chu_xac_minh) IN (0, 4)),
    ADD CONSTRAINT chk_bgcs_xac_minh_khong_tang CHECK (NOT tang_bat_thuong OR ket_qua_xac_minh IS NULL),
    ADD CONSTRAINT chk_bgcs_ket_qua CHECK (ket_qua_xac_minh IS NULL
        OR (ket_qua_xac_minh = 'Đã duyệt' AND trang_thai_ghi = 'Đã ghi nhận' AND loai_ngoai_le IS NOT NULL)
        OR (ket_qua_xac_minh = 'Từ chối' AND trang_thai_ghi = 'Chưa ghi nhận/Đồng hồ lỗi'
            AND loai_ngoai_le IS NULL)),
    ADD CONSTRAINT chk_bgcs_ngoai_le_dau_vao CHECK (
        (gia_tri_quay_vong IS NOT NULL) = (loai_ngoai_le IS NOT DISTINCT FROM 'Quay vòng số')
        AND (chi_so_cuoi_cu IS NOT NULL) = (loai_ngoai_le IS NOT DISTINCT FROM 'Thay đồng hồ')
        AND (chi_so_dau_moi IS NOT NULL) = (loai_ngoai_le IS NOT DISTINCT FROM 'Thay đồng hồ')),
    ADD CONSTRAINT chk_bgcs_ngoai_le_da_duyet
        CHECK (loai_ngoai_le IS NULL OR ket_qua_xac_minh IS NOT DISTINCT FROM 'Đã duyệt'),
    ADD CONSTRAINT chk_bgcs_quay_vong CHECK (gia_tri_quay_vong IS NULL OR (chi_so_hien_tai IS NOT NULL
        AND chi_so_hien_tai < chi_so_ky_truoc AND gia_tri_quay_vong > chi_so_ky_truoc)),
    ADD CONSTRAINT chk_bgcs_thay_dong_ho CHECK (chi_so_cuoi_cu IS NULL OR (chi_so_hien_tai IS NOT NULL
        AND chi_so_dau_moi IS NOT NULL AND chi_so_cuoi_cu >= chi_so_ky_truoc
        AND chi_so_dau_moi <= chi_so_hien_tai));

CREATE INDEX idx_bgcs_cho_xac_minh ON bang_ghi_chi_so (ky_ghi_chi_so)
    WHERE trang_thai_ghi = 'Chờ xác minh ngoại lệ';
