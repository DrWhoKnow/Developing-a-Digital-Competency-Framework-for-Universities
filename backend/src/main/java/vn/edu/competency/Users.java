package vn.edu.competency;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;

@Repository
class Users {

    record Account(long id, String username, String passwordHash, String fullName, String role, boolean active, int sessionVersion) {}
    /** Cho màn Tài khoản: không kèm mã băm mật khẩu. */
    record Listed(long id, String username, String fullName, String role, long group, boolean active) {}

    private static final String ACCOUNT =
            "SELECT id, username, password_hash, full_name, role, active, session_version FROM app_user WHERE ";

    private final JdbcClient db;
    private final PasswordEncoder encoder;

    Users(JdbcClient db, PasswordEncoder encoder) {
        this.db = db;
        this.encoder = encoder;
    }

    Optional<Account> find(String username) {
        return db.sql(ACCOUNT + "username = ?")
                .param(username)
                .query(Account.class)
                .optional();
    }

    Optional<Account> findByEmail(String email) {
        return db.sql(ACCOUNT + "email = lower(?)")
                .param(email)
                .query(Account.class)
                .optional();
    }

    Optional<Account> findById(long id) {
        return db.sql(ACCOUNT + "id = ?").param(id).query(Account.class).optional();
    }

    /** Quản trị trước, rồi chuyên viên theo tên. */
    List<Listed> list() {
        return db.sql("""
                SELECT id, username, full_name, role, group_id AS "group", active FROM app_user
                ORDER BY role, full_name, username""").query(Listed.class).list();
    }

    boolean matches(String password, Account account) {
        return encoder.matches(password, account.passwordHash());
    }

    /** Trả về số phiên bản mới: phiên đăng nhập mang số cũ hết hiệu lực. */
    int setPassword(long id, String password) {
        return db.sql("""
                UPDATE app_user SET password_hash = ?, session_version = session_version + 1
                WHERE id = ? RETURNING session_version""")
                .params(encoder.encode(password), id).query(Integer.class).single();
    }

    void setActive(long id, boolean active) {
        db.sql("UPDATE app_user SET active = ? WHERE id = ?").params(active, id).update();
    }

    void setGroup(long id, long group) {
        db.sql("UPDATE app_user SET group_id = ? WHERE id = ?").params(group, id).update();
    }

    /** Cho phép tài khoản này đăng nhập bằng Google với email đã cho. */
    void linkEmail(String username, String email) {
        db.sql("UPDATE app_user SET email = lower(?) WHERE username = ?").params(email, username).update();
    }

    boolean isEmpty() {
        return db.sql("SELECT count(*) FROM app_user").query(Long.class).single() == 0;
    }

    long create(String username, String password, String fullName, String role) {
        return db.sql("INSERT INTO app_user (username, password_hash, full_name, role) VALUES (?, ?, ?, ?) RETURNING id")
                .params(username, encoder.encode(password), fullName, role)
                .query(Long.class)
                .single();
    }
}
