-- Phiếu yêu cầu hỗ trợ mẫu (UC06, docs/demo/kich-ban-demo.md). Chạy sau R__seed_01 đến 07. Màn hình điều phối và
-- xử lý phiếu (UC07) chưa có, nên bốn phiếu này cho thấy các trạng thái mà cư dân sẽ theo dõi được.
-- Người gửi là cư dân 0900000006 ở A-0101, BQL 0900000002 điều phối, kỹ thuật viên 0900000003 xử lý.
-- Thời điểm tính lùi từ lúc seed. Chạy lại an toàn: phiếu nhận dạng theo (căn hộ, tiêu đề), dòng thời gian chỉ
-- chèn khi phiếu chưa có dòng nào.
INSERT INTO phieu_yeu_cau_ho_tro (ma_cu_dan, ma_can_ho, ma_nvbql_dieu_phoi, ma_nv_ky_thuat, phan_loai_su_co, tieu_de,
    mo_ta_chi_tiet, vi_tri, muc_do_uu_tien, thoi_gian_gui, han_hoan_thanh_sla, thoi_gian_tam_hoan,
    thoi_gian_hoan_thanh, trang_thai_ticket, ket_qua_tuan_thu_sla, ly_do_tu_choi_hoac_tam_hoan, ket_qua_nghiem_thu)
SELECT c.ma_cu_dan, 'A-0101', b.ma_nv, CASE WHEN v.giao_viec THEN kt.ma_nv END, v.phan_loai, v.tieu_de, v.mo_ta,
    v.vi_tri, v.uu_tien, m.gui, m.gui + v.sla, m.gui + v.tam_hoan, m.gui + v.hoan_thanh, v.trang_thai, v.tuan_thu,
    v.ly_do, v.nghiem_thu
FROM (VALUES
        ('Kỹ thuật', 'Đèn hành lang tầng 1 không sáng', 'Bóng đèn trước cửa căn hộ tắt hẳn từ tối qua, đi lại khó.',
            'Hành lang tầng 1', 'Trung bình', true, interval '10 days', interval '48 hours', NULL::interval,
            interval '26 hours', 'Đã hoàn thành', 'Đúng hạn', NULL, 'Đã thay bóng đèn mới, đèn sáng bình thường'),
        ('Kỹ thuật', 'Vòi nước bếp bị rò rỉ', 'Nước rỉ ở chân vòi bếp, đã khóa van tổng khi không dùng.',
            'Bếp', 'Cao', true, interval '1 day', interval '48 hours', NULL, NULL, 'Đang xử lý', NULL, NULL, NULL),
        ('Kỹ thuật', 'Chuông cửa không kêu', 'Bấm chuông không có tiếng, đã thử thay pin nhưng vẫn không được.',
            'Cửa chính', 'Thấp', true, interval '4 days', interval '7 days', interval '25 hours', NULL,
            'Tạm hoãn / Chờ vật tư', NULL, 'Chờ nhà cung cấp giao bộ chuông mới', NULL),
        ('Dịch vụ', 'Nhờ sơn lại phòng khách', 'Tường phòng khách bị ố, nhờ Ban quản lý cho người sơn lại.',
            'Phòng khách', 'Thấp', false, interval '6 days', NULL, NULL, NULL, 'Từ chối tiếp nhận', NULL,
            'Sửa chữa bên trong căn hộ do chủ hộ tự thực hiện', NULL))
    AS v (phan_loai, tieu_de, mo_ta, vi_tri, uu_tien, giao_viec, lui, sla, tam_hoan, hoan_thanh, trang_thai, tuan_thu,
        ly_do, nghiem_thu)
CROSS JOIN LATERAL (SELECT date_trunc('hour', now()) - v.lui AS gui) AS m
JOIN nguoi_dung_he_thong n ON n.so_dien_thoai = '0900000006'
JOIN cu_dan c ON c.ma_nguoi_dung = n.ma_nguoi_dung
CROSS JOIN (
    SELECT q.ma_nv FROM nhan_vien_bql q
    JOIN nguoi_dung_he_thong nq ON nq.ma_nguoi_dung = q.ma_nguoi_dung
    WHERE nq.so_dien_thoai = '0900000002') AS b
CROSS JOIN (
    SELECT k.ma_nv FROM nhan_vien_ky_thuat k
    JOIN nguoi_dung_he_thong nk ON nk.ma_nguoi_dung = k.ma_nguoi_dung
    WHERE nk.so_dien_thoai = '0900000003') AS kt
WHERE NOT EXISTS (
    SELECT 1 FROM phieu_yeu_cau_ho_tro p WHERE p.ma_can_ho = 'A-0101' AND p.tieu_de = v.tieu_de);

-- Dòng thời gian: dòng cuối của mỗi phiếu khớp trang_thai_ticket (spec 0038)
INSERT INTO lich_su_phieu_ho_tro (ma_ticket, trang_thai, thoi_diem, ma_nguoi_thuc_hien, ghi_chu)
SELECT p.ma_ticket, v.trang_thai, p.thoi_gian_gui + v.sau, n.ma_nguoi_dung, v.ghi_chu
FROM (VALUES
        ('Đèn hành lang tầng 1 không sáng', 'Chờ tiếp nhận', interval '0', '0900000006', NULL),
        ('Đèn hành lang tầng 1 không sáng', 'Đã giao việc', interval '2 hours', '0900000002', NULL),
        ('Đèn hành lang tầng 1 không sáng', 'Đang xử lý', interval '25 hours', '0900000003', NULL),
        ('Đèn hành lang tầng 1 không sáng', 'Đã hoàn thành', interval '26 hours', '0900000003',
            'Đã thay bóng đèn mới'),
        ('Vòi nước bếp bị rò rỉ', 'Chờ tiếp nhận', interval '0', '0900000006', NULL),
        ('Vòi nước bếp bị rò rỉ', 'Đã giao việc', interval '1 hour', '0900000002', NULL),
        ('Vòi nước bếp bị rò rỉ', 'Đang xử lý', interval '3 hours', '0900000003', 'Đang kiểm tra gioăng của vòi'),
        ('Chuông cửa không kêu', 'Chờ tiếp nhận', interval '0', '0900000006', NULL),
        ('Chuông cửa không kêu', 'Đã giao việc', interval '3 hours', '0900000002', NULL),
        ('Chuông cửa không kêu', 'Đang xử lý', interval '24 hours', '0900000003', NULL),
        ('Chuông cửa không kêu', 'Tạm hoãn / Chờ vật tư', interval '25 hours', '0900000003',
            'Chờ nhà cung cấp giao bộ chuông mới'),
        ('Nhờ sơn lại phòng khách', 'Chờ tiếp nhận', interval '0', '0900000006', NULL),
        ('Nhờ sơn lại phòng khách', 'Từ chối tiếp nhận', interval '4 hours', '0900000002',
            'Sửa chữa bên trong căn hộ do chủ hộ tự thực hiện'))
    AS v (tieu_de, trang_thai, sau, so_dien_thoai, ghi_chu)
JOIN phieu_yeu_cau_ho_tro p ON p.ma_can_ho = 'A-0101' AND p.tieu_de = v.tieu_de
JOIN nguoi_dung_he_thong n ON n.so_dien_thoai = v.so_dien_thoai
WHERE NOT EXISTS (SELECT 1 FROM lich_su_phieu_ho_tro l WHERE l.ma_ticket = p.ma_ticket)
ORDER BY p.thoi_gian_gui, v.sau;
