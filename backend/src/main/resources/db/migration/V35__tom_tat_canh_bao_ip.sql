-- Email tóm tắt khi cảnh báo IP vượt trần (spec 0037).

CREATE SEQUENCE seq_tom_tat_canh_bao_ip AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE;

CREATE TABLE tom_tat_canh_bao_ip (
    ma VARCHAR(12) PRIMARY KEY
        DEFAULT 'TTIP' || lpad(nextval('seq_tom_tat_canh_bao_ip')::text, 8, '0'),
    gui_luc TIMESTAMPTZ NOT NULL,
    so_ip_sap_chan INTEGER NOT NULL,
    so_ip_da_chan INTEGER NOT NULL,
    so_nguoi_nhan INTEGER NOT NULL,
    CONSTRAINT chk_tom_tat_canh_bao_ip_ma CHECK (ma ~ '^TTIP[0-9]{8}$'),
    CONSTRAINT chk_tom_tat_canh_bao_ip_so_ip_sap_chan CHECK (so_ip_sap_chan >= 0),
    CONSTRAINT chk_tom_tat_canh_bao_ip_so_ip_da_chan CHECK (so_ip_da_chan >= 0),
    CONSTRAINT chk_tom_tat_canh_bao_ip_so_nguoi_nhan CHECK (so_nguoi_nhan >= 0)
);

COMMENT ON TABLE tom_tat_canh_bao_ip IS
    'Lịch sử thư tóm tắt cảnh báo IP vượt trần đã xếp gửi (spec 0037), để giữ khoảng cách 60 phút';

-- Cho phép kiểm khoảng cách 60 phút và job dọn
CREATE INDEX idx_tom_tat_canh_bao_ip_gui_luc ON tom_tat_canh_bao_ip (gui_luc);

CREATE SEQUENCE seq_canh_bao_ip_bi_bo AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE;

-- ma_tom_tat NULL nghĩa là dòng đang chờ; không có khóa ngoại tới IP vì khóa IP không phải thực thể
CREATE TABLE canh_bao_ip_bi_bo (
    ma VARCHAR(12) PRIMARY KEY
        DEFAULT 'CBBO' || lpad(nextval('seq_canh_bao_ip_bi_bo')::text, 8, '0'),
    muc VARCHAR(10) NOT NULL,
    loai VARCHAR(20) NOT NULL,
    khoa_ip VARCHAR(45) NOT NULL,
    so_lan_bo INTEGER NOT NULL DEFAULT 1,
    bo_dau_luc TIMESTAMPTZ NOT NULL,
    bo_cuoi_luc TIMESTAMPTZ NOT NULL,
    ma_tom_tat VARCHAR(12) NULL REFERENCES tom_tat_canh_bao_ip (ma) ON DELETE CASCADE,
    CONSTRAINT chk_canh_bao_ip_bi_bo_ma CHECK (ma ~ '^CBBO[0-9]{8}$'),
    CONSTRAINT chk_canh_bao_ip_bi_bo_muc CHECK (muc IN ('SAP_CHAN', 'DA_CHAN')),
    CONSTRAINT chk_canh_bao_ip_bi_bo_loai CHECK (loai IN ('DANG_NHAP', 'QUEN_MAT_KHAU')),
    CONSTRAINT chk_canh_bao_ip_bi_bo_khoa_ip CHECK (khoa_ip ~ '^([0-9]{1,3}(\.[0-9]{1,3}){3}|[0-9a-f:]+/64)$'),
    CONSTRAINT chk_canh_bao_ip_bi_bo_so_lan_bo CHECK (so_lan_bo >= 1),
    CONSTRAINT chk_canh_bao_ip_bi_bo_thoi_gian CHECK (bo_cuoi_luc >= bo_dau_luc)
);

COMMENT ON TABLE canh_bao_ip_bi_bo IS
    'Cảnh báo IP bị bỏ vì vượt trần, mỗi (mức, loại, khóa IP) một dòng chờ (spec 0037)';

-- Mỗi bộ (mức, loại, khóa IP) có nhiều nhất một dòng chờ
CREATE UNIQUE INDEX uq_canh_bao_ip_bi_bo_cho ON canh_bao_ip_bi_bo (muc, loai, khoa_ip) WHERE ma_tom_tat IS NULL;

CREATE INDEX idx_canh_bao_ip_bi_bo_ma_tom_tat ON canh_bao_ip_bi_bo (ma_tom_tat);

-- Job dọn dòng chờ cũ
CREATE INDEX idx_canh_bao_ip_bi_bo_bo_cuoi_luc ON canh_bao_ip_bi_bo (bo_cuoi_luc);
