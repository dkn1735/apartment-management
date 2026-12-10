-- Cảnh báo chủ động khi IP sắp bị chặn (spec 0035).

-- NULL nghĩa là đợt đếm hiện tại chưa cảnh báo; câu giữ lượt đặt lại NULL khi mở đợt mới
ALTER TABLE dang_nhap_sai_ip ADD COLUMN canh_bao_luc TIMESTAMPTZ NULL;
ALTER TABLE yeu_cau_dat_lai_ip ADD COLUMN canh_bao_luc TIMESTAMPTZ NULL;

CREATE SEQUENCE seq_canh_bao_ip_da_gui AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE;

-- Không có khóa ngoại: khóa IP không phải thực thể, và dòng lịch sử phải còn khi dòng đếm bị xóa
CREATE TABLE canh_bao_ip_da_gui (
    ma VARCHAR(12) PRIMARY KEY
        DEFAULT 'CBIP' || lpad(nextval('seq_canh_bao_ip_da_gui')::text, 8, '0'),
    loai VARCHAR(20) NOT NULL,
    khoa_ip VARCHAR(45) NOT NULL,
    gui_luc TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_canh_bao_ip_da_gui_ma CHECK (ma ~ '^CBIP[0-9]{8}$'),
    CONSTRAINT chk_canh_bao_ip_da_gui_loai CHECK (loai IN ('DANG_NHAP', 'QUEN_MAT_KHAU')),
    CONSTRAINT chk_canh_bao_ip_da_gui_khoa_ip CHECK (khoa_ip ~ '^([0-9]{1,3}(\.[0-9]{1,3}){3}|[0-9a-f:]+/64)$')
);

COMMENT ON TABLE canh_bao_ip_da_gui IS
    'Lịch sử cảnh báo IP sắp bị chặn đã xếp gửi (spec 0035), để giữ trần mỗi giờ';

-- Cho phép đếm trần và job dọn
CREATE INDEX idx_canh_bao_ip_da_gui_gui_luc ON canh_bao_ip_da_gui (gui_luc);
