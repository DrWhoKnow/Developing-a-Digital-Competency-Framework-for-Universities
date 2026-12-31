package vn.edu.competency;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CompetencyApplication {
    public static void main(String[] args) {
        // DB_URL đặt tay thì được ưu tiên hơn DATABASE_URL do nhà cung cấp cấp.
        if (System.getenv("DB_URL") == null) {
            DatabaseUrl.parse(System.getenv("DATABASE_URL")).forEach(System::setProperty);
        }
        SpringApplication.run(CompetencyApplication.class, args);
    }
}
