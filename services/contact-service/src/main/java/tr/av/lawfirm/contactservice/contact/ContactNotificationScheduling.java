package tr.av.lawfirm.contactservice.contact;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import tr.av.lawfirm.contactservice.common.properties.ContactProperties;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class ContactNotificationScheduling implements SchedulingConfigurer {

    static final String MAIL_EXECUTOR = "contactMailExecutor";
    static final int MAIL_QUEUE_CAPACITY = 20;

    private final ContactNotificationRetry retry;
    private final Duration interval;

    public ContactNotificationScheduling(ContactNotificationRetry retry, ContactProperties properties) {
        this.retry = retry;
        this.interval = properties.notificationRetryInterval();
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addFixedDelayTask(new FixedDelayTask(retry::retryPending, interval, interval));
    }

    // WHY: not a default candidate, or Spring Boot would drop its own applicationTaskExecutor in favour of this one.
    @Bean(name = MAIL_EXECUTOR, defaultCandidate = false)
    @Qualifier(MAIL_EXECUTOR)
    static ThreadPoolTaskExecutor contactMailExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("contact-mail-");
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(MAIL_QUEUE_CAPACITY);
        // WHY: gives a mail in progress a chance to be marked as sent; a slower send can still go out twice after a restart.
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(5);
        return executor;
    }
}
