-- Công tắc riêng cho thư tóm tắt cảnh báo IP vượt trần (spec 0040).

-- Mặc định bật để người nhận thư tóm tắt giống hệt spec 0037 cho tới khi ai đó đổi
ALTER TABLE quan_tri_vien
    ADD COLUMN nhan_tom_tat_canh_bao_ip BOOLEAN NOT NULL DEFAULT true;

COMMENT ON COLUMN quan_tri_vien.nhan_tom_tat_canh_bao_ip IS
    'Nhận email tóm tắt khi cảnh báo IP vượt trần, thêm điều kiện bên cạnh hai công tắc mức (spec 0040)';
