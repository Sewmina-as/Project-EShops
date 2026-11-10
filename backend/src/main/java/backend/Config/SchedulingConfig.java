package backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on {@code @Scheduled} jobs (currently: cancelling unpaid orders). */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
