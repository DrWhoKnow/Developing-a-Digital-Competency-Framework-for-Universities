-- Khung MẪU (dữ liệu giả), chờ khung chính thức của trường.
INSERT INTO framework_version (label, published_at) VALUES ('1.0', now());

INSERT INTO area (version_id, code, name, icon, group_code, position) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 'tb', 'Thiết bị và phần mềm', 'monitor', 'base', 1);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'tb'), 'Vận hành thiết bị số', 5, 1);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'tb'), 'Sử dụng phần mềm văn phòng', 5, 2);

INSERT INTO area (version_id, code, name, icon, group_code, position) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 'tt', 'Thông tin và dữ liệu', 'database', 'base', 2);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'tt'), 'Tìm kiếm và lọc thông tin', 5, 1);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'tt'), 'Đánh giá độ tin cậy của nguồn', 5, 2);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'tt'), 'Quản lý dữ liệu, hồ sơ số', 5, 3);

INSERT INTO area (version_id, code, name, icon, group_code, position) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 'gt', 'Giao tiếp và hợp tác', 'messages-square', 'create', 3);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'gt'), 'Trao đổi qua nền tảng số', 5, 1);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'gt'), 'Hợp tác trực tuyến', 5, 2);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'gt'), 'Ứng xử và danh tính số', 5, 3);

INSERT INTO area (version_id, code, name, icon, group_code, position) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 'nd', 'Sáng tạo nội dung số', 'pen-line', 'create', 4);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'nd'), 'Soạn thảo văn bản, bảng tính, trình chiếu', 6, 1);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'nd'), 'Biên tập và tích hợp nội dung', 5, 2);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'nd'), 'Bản quyền và giấy phép', 4, 3);

INSERT INTO area (version_id, code, name, icon, group_code, position) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 'at', 'An toàn', 'shield-check', 'apply', 5);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'at'), 'Bảo vệ thiết bị', 5, 1);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'at'), 'Bảo vệ dữ liệu cá nhân và quyền riêng tư', 6, 2);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'at'), 'Bảo vệ sức khỏe khi làm việc số', 4, 3);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'at'), 'Bảo vệ môi trường khi dùng thiết bị', 5, 4);

INSERT INTO area (version_id, code, name, icon, group_code, position) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 'vd', 'Giải quyết vấn đề', 'lightbulb', 'apply', 6);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'vd'), 'Xử lý sự cố kỹ thuật', 4, 1);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'vd'), 'Chọn công cụ số phù hợp', 3, 2);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'vd'), 'Tư duy tính toán', 3, 3);

INSERT INTO area (version_id, code, name, icon, group_code, position) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 'nv', 'Nghiệp vụ hành chính', 'briefcase', 'apply', 7);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'nv'), 'Phần mềm quản lý văn bản', 5, 1);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'nv'), 'Ký số và xử lý hồ sơ điện tử', 5, 2);
INSERT INTO criterion (area_id, name, max_points, position) VALUES ((SELECT id FROM area WHERE code = 'nv'), 'Phân tích số liệu hành chính', 5, 3);

INSERT INTO score_level (version_id, min_points, name) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 0, 'Chưa đạt');
INSERT INTO score_level (version_id, min_points, name) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 50, 'Đạt');
INSERT INTO score_level (version_id, min_points, name) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 65, 'Khá');
INSERT INTO score_level (version_id, min_points, name) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 80, 'Tốt');
INSERT INTO score_level (version_id, min_points, name) VALUES ((SELECT id FROM framework_version WHERE label = '1.0'), 90, 'Xuất sắc');
