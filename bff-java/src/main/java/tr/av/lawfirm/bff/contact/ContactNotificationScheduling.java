package tr.av.lawfirm.bff.contact;

import java.time.Duration;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import tr.av.lawfirm.bff.common.properties.ContactProperties;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class ContactNotificationScheduling implements SchedulingConfigurer {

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
}
