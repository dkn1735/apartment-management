-- Gộp thư cảnh báo IP theo đợt 5 phút (spec 0041).

CREATE SEQUENCE seq_dot_gop_canh_bao_ip AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE;

-- dong_luc NULL nghĩa là đợt chưa đóng; so_ip và so_nguoi_nhan chỉ có giá trị khi đã đóng
CREATE TABLE dot_gop_canh_bao_ip (
    ma VARCHAR(12) PRIMARY KEY
        DEFAULT 'DGIP' || lpad(nextval('seq_dot_gop_canh_bao_ip')::text, 8, '0'),
    muc VARCHAR(10) NOT NULL,
    mo_luc TIMESTAMPTZ NOT NULL,
    het_luc TIMESTAMPTZ NOT NULL,
    dong_luc TIMESTAMPTZ NULL,
    so_ip INTEGER NULL,
    so_nguoi_nhan INTEGER NULL,
    CONSTRAINT chk_dot_gop_canh_bao_ip_ma CHECK (ma ~ '^DGIP[0-9]{8}$'),
    CONSTRAINT chk_dot_gop_canh_bao_ip_muc CHECK (muc IN ('SAP_CHAN', 'DA_CHAN')),
    CONSTRAINT chk_dot_gop_canh_bao_ip_het_luc CHECK (het_luc > mo_luc),
    CONSTRAINT chk_dot_gop_canh_bao_ip_so_ip CHECK (so_ip >= 0),
    CONSTRAINT chk_dot_gop_canh_bao_ip_so_nguoi_nhan CHECK (so_nguoi_nhan >= 0),
    CONSTRAINT chk_dot_gop_canh_bao_ip_dong CHECK (
        (dong_luc IS NULL) = (so_ip IS NULL) AND (dong_luc IS NULL) = (so_nguoi_nhan IS NULL))
);

COMMENT ON TABLE dot_gop_canh_bao_ip IS
    'Đợt gộp thư cảnh báo IP của một mức: các IP chạm mức trong đợt được gửi chung một thư khi đợt đóng (spec 0041)';

-- Mỗi mức có nhiều nhất một đợt chưa đóng
CREATE UNIQUE INDEX uq_dot_gop_canh_bao_ip_mo ON dot_gop_canh_bao_ip (muc) WHERE dong_luc IS NULL;

-- Cho bước dọn đợt cũ
CREATE INDEX idx_dot_gop_canh_bao_ip_mo_luc ON dot_gop_canh_bao_ip (mo_luc);

-- Ba cột thêm đều cho phép NULL, không backfill: dòng cũ là thư riêng (ma_dot NULL)
ALTER TABLE canh_bao_ip_da_gui
    ADD COLUMN ma_dot VARCHAR(12) NULL REFERENCES dot_gop_canh_bao_ip (ma) ON DELETE SET NULL,
    ADD COLUMN so_lan INTEGER NULL,
    ADD COLUMN moc_luc TIMESTAMPTZ NULL,
    ADD CONSTRAINT chk_canh_bao_ip_da_gui_moc_luc CHECK (ma_dot IS NULL OR moc_luc IS NOT NULL),
    ADD CONSTRAINT chk_canh_bao_ip_da_gui_so_lan CHECK (so_lan IS NULL OR so_lan >= 1);

-- Cột đầu là ma_dot nên index này cũng phục vụ khóa ngoại
CREATE UNIQUE INDEX uq_canh_bao_ip_da_gui_thanh_vien
    ON canh_bao_ip_da_gui (ma_dot, loai, khoa_ip) WHERE ma_dot IS NOT NULL;

COMMENT ON TABLE canh_bao_ip_da_gui IS
    'Lịch sử cảnh báo IP đã xếp gửi, thư riêng hoặc thành viên đợt gộp (spec 0035, 0036, 0041), để giữ trần mỗi giờ của từng mức';
