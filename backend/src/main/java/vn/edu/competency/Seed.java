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

    Seed(Users users, JdbcClient db, Environment env) {
        this.users = users;
        this.db = db;
        this.env = env;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!users.isEmpty()) {
            return;
        }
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
