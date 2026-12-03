package ir.negahdar.salamat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class NegahdarSalamatApplication {
    public static void main(String[] args) {
        SpringApplication.run(NegahdarSalamatApplication.class, args);
    }
}
