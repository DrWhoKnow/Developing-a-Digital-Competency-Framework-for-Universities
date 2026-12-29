package vn.edu.competency;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;

@Repository
class Users {

    record Account(long id, String username, String passwordHash, String fullName, String role) {}

    private final JdbcClient db;
    private final PasswordEncoder encoder;

    Users(JdbcClient db, PasswordEncoder encoder) {
        this.db = db;
        this.encoder = encoder;
    }

    Optional<Account> find(String username) {
        return db.sql("SELECT id, username, password_hash, full_name, role FROM app_user WHERE username = ?")
                .param(username)
                .query(Account.class)
                .optional();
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
