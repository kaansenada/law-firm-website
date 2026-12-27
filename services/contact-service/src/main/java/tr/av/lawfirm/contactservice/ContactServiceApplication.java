package tr.av.lawfirm.contactservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Import;
import tr.av.lawfirm.websupport.ApiExceptionHandler;
import tr.av.lawfirm.websupport.ClockConfig;

@SpringBootApplication
@ConfigurationPropertiesScan
@Import({ApiExceptionHandler.class, ClockConfig.class})
public class ContactServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ContactServiceApplication.class, args);
    }
}
