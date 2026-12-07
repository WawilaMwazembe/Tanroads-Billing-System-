package tz.go.tanroads.billing;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TanroadsBillingApplication {

    public static void main(String[] args) {
        SpringApplication.run(TanroadsBillingApplication.class, args);
    }

    /** Single clock for "today" so bills, due dates and ageing use Tanzania time and tests can fix the date. */
    @Bean
    Clock clock(@Value("${app.time-zone:Africa/Dar_es_Salaam}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
