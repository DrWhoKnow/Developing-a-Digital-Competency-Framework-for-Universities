package vn.edu.competency;

import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Tạo tài khoản đầu tiên khi database trống. Dữ liệu mẫu chỉ có ở profile "dev". */
@Component
class Seed implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(Seed.class);

    private final Users users;
    private final JdbcClient db;
    private final Environment env;
    private final Groups groups;

    Seed(Users users, JdbcClient db, Environment env, Groups groups) {
        this.groups = groups;
        this.users = users;
        this.db = db;
        this.env = env;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.isEmpty()) {
            createFirstAccounts();
        }
        if (env.acceptsProfiles(Profiles.of("dev")) && users.find("cv01").isEmpty()) {
            seedSampleStaff();
        }
        // Hai nhóm mẫu, khung sao từ nhóm chung; chỉ tạo khi chưa từng thêm nhóm nào.
        if (env.acceptsProfiles(Profiles.of("dev"))
                && db.sql("SELECT count(*) FROM staff_group").query(Integer.class).single() == 1) {
            groups.create("Đào tạo", Groups.DEFAULT);
            groups.create("Công tác sinh viên", Groups.DEFAULT);
        }
        // Chỉ thêm đề xuất mẫu khi chưa từng có đề xuất nào: xóa hết rồi khởi động lại cũng không hiện lại.
        if (env.acceptsProfiles(Profiles.of("dev"))
                && !db.sql("SELECT is_called FROM proposal_id_seq").query(Boolean.class).single()) {
            seedSampleProposals();
        }
        // Email được đăng nhập bằng Google trên máy lập trình, khai trong config/application.yml (không commit).
        var email = env.getProperty("app.dev-google.email", "");
        if (env.acceptsProfiles(Profiles.of("dev")) && !email.isBlank()) {
            users.linkEmail(env.getProperty("app.dev-google.username", "thao"), email);
        }
    }

    private void createFirstAccounts() {
        if (env.acceptsProfiles(Profiles.of("dev"))) {
            seedDev();
        } else if (!env.getProperty("app.admin.password", "").isBlank()) {
            users.create(env.getRequiredProperty("app.admin.username"), env.getRequiredProperty("app.admin.password"), "Quản trị", "ADMIN");
        } else {
            log.warn("Chưa có tài khoản nào. Đặt biến môi trường APP_ADMIN_PASSWORD rồi chạy lại.");
        }
    }

    private void seedDev() {
        var staffPassword = env.getRequiredProperty("app.dev-seed.staff-password");
        users.create("admin", env.getRequiredProperty("app.dev-seed.admin-password"), "Quản trị", "ADMIN");
        long thao = users.create("thao", staffPassword, "Nguyễn Thị Phương Thảo", "STAFF");
        users.create("moi", staffPassword, "Chuyên viên mới", "STAFF"); // chưa có điểm, để thử màn rỗng

        score(thao, "Vận hành thiết bị số", 5);
        score(thao, "Sử dụng phần mềm văn phòng", 4);
        score(thao, "Tìm kiếm và lọc thông tin", 5);
        score(thao, "Đánh giá độ tin cậy của nguồn", 3);
        score(thao, "Quản lý dữ liệu, hồ sơ số", 4);
        score(thao, "Trao đổi qua nền tảng số", 5);
        score(thao, "Hợp tác trực tuyến", 4);
        score(thao, "Ứng xử và danh tính số", 3);
        score(thao, "Soạn thảo văn bản, bảng tính, trình chiếu", 5);
        score(thao, "Biên tập và tích hợp nội dung", 3);
        score(thao, "Bản quyền và giấy phép", 1);
        score(thao, "Bảo vệ thiết bị", 5);
        score(thao, "Bảo vệ dữ liệu cá nhân và quyền riêng tư", 2);
        score(thao, "Bảo vệ sức khỏe khi làm việc số", 3);
        score(thao, "Bảo vệ môi trường khi dùng thiết bị", 3);
        score(thao, "Xử lý sự cố kỹ thuật", 3);
        score(thao, "Chọn công cụ số phù hợp", 2);
        score(thao, "Tư duy tính toán", 2);
        score(thao, "Phần mềm quản lý văn bản", 5);
        score(thao, "Ký số và xử lý hồ sơ điện tử", 2);
        score(thao, "Phân tích số liệu hành chính", 3);

        task(thao, "Bảo vệ dữ liệu cá nhân và quyền riêng tư", "Nộp chứng nhận tập huấn an toàn thông tin", 4, "OPEN", LocalDate.now().minusDays(9));
        task(thao, "Bản quyền và giấy phép", "Làm bài kiểm tra ngắn 15 câu", 3, "OPEN", null);
        task(thao, "Ký số và xử lý hồ sơ điện tử", "Hai hồ sơ đã ký số trong quý IV", 3, "WAITING", null);
    }

    /** Đề xuất mẫu khớp với văn bản mẫu ở màn Duyệt đề xuất. */
    private void seedSampleProposals() {
        proposal("ADD", "at", null, "Dùng công cụ AI an toàn khi soạn thảo văn bản", 4, "Điều 5, khoản 1",
                "Chuyên viên không đưa dữ liệu cá nhân, tài liệu mật vào công cụ trí tuệ nhân tạo khi soạn thảo văn bản.", "");
        proposal("ADD", "at", null, "Xác thực hai lớp cho tài khoản công vụ", 3, "Điều 5, khoản 2",
                "Tài khoản công vụ phải bật xác thực hai lớp.", "Có thể trùng với “Bảo vệ thiết bị”");
        proposal("EDIT", "nv", "Ký số và xử lý hồ sơ điện tử", "Ký số và xử lý hồ sơ điện tử", 7, "Điều 6, khoản 1",
                "Toàn bộ văn bản đi được ký số và xử lý trên hệ thống quản lý văn bản.", "");
        proposal("EDIT", "nv", "Phân tích số liệu hành chính", "Phân tích và trực quan hóa số liệu hành chính", 5,
                "Điều 6, khoản 2", "Báo cáo định kỳ phải kèm bảng số liệu và biểu đồ trực quan.", "");
        proposal("DELETE", null, "Bảo vệ môi trường khi dùng thiết bị", null, null, "Điều 7, khoản 1",
                "Nội dung về tiết kiệm điện và xử lý thiết bị cũ thực hiện theo quy chế quản lý tài sản.", "");
        proposal("ADD", "tt", null, "Tham gia tập huấn chuyển đổi số hằng năm", 2, "", "", "Không tìm thấy đoạn căn cứ trong văn bản");
    }

    private void proposal(String kind, String area, String criterion, String name, Integer points, String ref, String quote, String note) {
        db.sql("""
                WITH p AS (INSERT INTO proposal (kind, area_code, skill_key, name, points, ref, quote, note, source, status)
                    VALUES (:kind, :area, (SELECT c.skill_key FROM criterion c JOIN area a ON a.id = c.area_id
                            WHERE c.name = :criterion AND a.version_id = %s), :name, :points, :ref, :quote, :note, 'AI', 'WAITING')
                    RETURNING id)
                INSERT INTO proposal_group (proposal_id, group_id) SELECT id, 1 FROM p"""
                .formatted(FrameworkQueries.currentOf(Groups.DEFAULT)))
                .param("kind", kind).param("area", area, java.sql.Types.VARCHAR).param("criterion", criterion, java.sql.Types.VARCHAR)
                .param("name", name, java.sql.Types.VARCHAR).param("points", points, java.sql.Types.INTEGER)
                .param("ref", ref).param("quote", quote).param("note", note)
                .update();
    }

    /** Chuyên viên giả để màn Tổng quan của quản trị có số liệu. Thêm cả vào database dev đã có sẵn. */
    private void seedSampleStaff() {
        var password = env.getRequiredProperty("app.dev-seed.staff-password");
        String[] names = {"Lê Văn An", "Trần Thị Bích", "Phạm Quốc Cường", "Đỗ Thị Dung", "Hoàng Minh Đức",
            "Vũ Thị Hằng", "Ngô Gia Huy", "Công Tằng Tôn Nữ Thị Ngọc Khuê", "Bùi Thanh Lâm", "Đặng Thu Mai"};
        int[] percent = {38, 55, 61, 68, 74, 79, 83, 88, 94, 47};
        for (int i = 0; i < names.length; i++) {
            long id = users.create("cv%02d".formatted(i + 1), password, names[i], "STAFF");
            // Làm tròn lệch nhau theo mã tiêu chí để mỗi lĩnh vực mạnh yếu khác nhau.
            db.sql("""
                    INSERT INTO score (user_id, criterion_id, points)
                    SELECT :user, c.id, least(c.max_points, greatest(0, round(c.max_points * :percent / 100.0
                           + (((c.position + :i + a.position * 2) %% 3) - 1) * 0.6)::int))
                    FROM criterion c JOIN area a ON a.id = c.area_id
                    WHERE a.version_id = %s""".formatted(FrameworkQueries.currentOf(Groups.DEFAULT)))
                    .param("user", id).param("percent", percent[i]).param("i", i)
                    .update();
            if (i % 3 == 0) {
                sampleTask(id, "Nộp chứng nhận tập huấn an toàn thông tin", "OPEN", LocalDate.now().minusDays(5 + i));
            }
            if (i % 4 == 1) {
                sampleTask(id, "Hồ sơ minh chứng chờ xác nhận", "WAITING", null);
            }
        }
    }

    // Gắn việc vào tiêu chí người này còn thiếu nhiều nhất.
    private void sampleTask(long user, String description, String status, LocalDate due) {
        db.sql("""
                INSERT INTO task (user_id, criterion_id, description, points, status, due_date)
                SELECT s.user_id, c.id, :description, 2, :status, :due
                FROM score s JOIN criterion c ON c.id = s.criterion_id
                WHERE s.user_id = :user AND s.points < c.max_points
                ORDER BY c.max_points - s.points DESC, c.id LIMIT 1""")
                .param("user", user).param("description", description).param("status", status)
                .param("due", due, java.sql.Types.DATE)
                .update();
    }

    private void score(long user, String criterion, int points) {
        db.sql("INSERT INTO score (user_id, criterion_id, points) SELECT ?, id, ? FROM criterion WHERE name = ?")
                .params(user, points, criterion).update();
    }

    private void task(long user, String criterion, String description, int points, String status, LocalDate due) {
        db.sql("""
                INSERT INTO task (user_id, criterion_id, description, points, status, due_date)
                SELECT :user, id, :description, :points, :status, :due FROM criterion WHERE name = :criterion""")
                .param("user", user).param("description", description).param("points", points)
                .param("status", status).param("due", due, java.sql.Types.DATE).param("criterion", criterion)
                .update();
    }
}
