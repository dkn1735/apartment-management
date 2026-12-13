-- Tùy chọn nhận cảnh báo IP của Quản trị viên và thư "đã bị chặn" (spec 0036).

-- Mặc định giữ đúng hành vi spec 0035: mọi Quản trị viên nhận thư "sắp bị chặn"
ALTER TABLE quan_tri_vien
    ADD COLUMN nhan_canh_bao_sap_chan BOOLEAN NOT NULL DEFAULT true,
    ADD COLUMN nhan_canh_bao_da_chan BOOLEAN NOT NULL DEFAULT false;

COMMENT ON COLUMN quan_tri_vien.nhan_canh_bao_sap_chan IS 'Nhận email khi một IP sắp bị chặn (spec 0036)';
COMMENT ON COLUMN quan_tri_vien.nhan_canh_bao_da_chan IS 'Nhận email khi một IP đã bị chặn (spec 0036)';

-- Dòng cũ đều là cảnh báo "sắp bị chặn"; bỏ DEFAULT để code luôn ghi rõ mức
ALTER TABLE canh_bao_ip_da_gui
    ADD COLUMN muc VARCHAR(10) NOT NULL DEFAULT 'SAP_CHAN',
    ADD CONSTRAINT chk_canh_bao_ip_da_gui_muc CHECK (muc IN ('SAP_CHAN', 'DA_CHAN'));
ALTER TABLE canh_bao_ip_da_gui ALTER COLUMN muc DROP DEFAULT;

COMMENT ON TABLE canh_bao_ip_da_gui IS
    'Lịch sử cảnh báo IP đã xếp gửi (spec 0035, 0036), để giữ trần mỗi giờ của từng mức';
