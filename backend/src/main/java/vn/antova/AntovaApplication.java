package vn.antova;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableAsync
@EnableScheduling
@SpringBootApplication
public class AntovaApplication {

    public static void main(String[] args) {
        // Java trên Windows gọi giờ Việt Nam là Asia/Saigon, PostgreSQL trên Debian từ chối tên cũ này.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(AntovaApplication.class, args);
    }
}
