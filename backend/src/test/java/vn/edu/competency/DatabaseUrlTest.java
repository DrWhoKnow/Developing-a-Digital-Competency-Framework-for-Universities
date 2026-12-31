package vn.edu.competency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DatabaseUrlTest {

    @Test
    void readsPostgresUrl() {
        var settings = DatabaseUrl.parse("postgres://app:p%40ss+w@db.local:5432/competency?sslmode=require");

        assertEquals("jdbc:postgresql://db.local:5432/competency?sslmode=require", settings.get("spring.datasource.url"));
        assertEquals("app", settings.get("spring.datasource.username"));
        assertEquals("p@ss+w", settings.get("spring.datasource.password"));
    }

    @Test
    void ignoresOtherValues() {
        assertTrue(DatabaseUrl.parse(null).isEmpty());
        assertTrue(DatabaseUrl.parse("mysql://a:b@host/db").isEmpty());
        assertTrue(DatabaseUrl.parse("jdbc:postgresql://host/db").isEmpty());
    }
}
