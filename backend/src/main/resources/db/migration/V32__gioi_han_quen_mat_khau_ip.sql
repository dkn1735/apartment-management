-- Giới hạn yêu cầu quên mật khẩu theo IP (spec 0031). Cùng hình dạng với dang_nhap_sai_ip để
-- dùng lại câu giữ lượt của spec 0009; cột mốc là lan_cuoi_luc.
CREATE TABLE yeu_cau_dat_lai_ip (
    khoa_ip VARCHAR(45) PRIMARY KEY,
    so_yeu_cau INTEGER DEFAULT 0 NOT NULL,
    khoa_tam_den TIMESTAMPTZ NULL,
    lan_cuoi_luc TIMESTAMPTZ NULL,
    CONSTRAINT chk_yeu_cau_dat_lai_ip_khoa_ip CHECK (khoa_ip ~ '^([0-9]{1,3}(\.[0-9]{1,3}){3}|[0-9a-f:]+/64)$'),
    CONSTRAINT chk_yeu_cau_dat_lai_ip_so_yeu_cau CHECK (so_yeu_cau >= 0)
);

COMMENT ON TABLE yeu_cau_dat_lai_ip IS
    'Bộ đếm yêu cầu đặt lại mật khẩu theo IP (spec 0031); IPv6 gộp theo /64';

-- Cho job dọn (AC-12)
CREATE INDEX idx_yeu_cau_dat_lai_ip_lan_cuoi_luc ON yeu_cau_dat_lai_ip (lan_cuoi_luc);
