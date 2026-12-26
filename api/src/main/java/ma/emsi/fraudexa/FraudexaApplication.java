package ma.emsi.fraudexa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FraudexaApplication {
    public static void main(String[] args) {
        SpringApplication.run(FraudexaApplication.class, args);
    }
}
