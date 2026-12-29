package tr.av.lawfirm.staffbff;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.context.annotation.Import;
import tr.av.lawfirm.websupport.ApiExceptionHandler;
import tr.av.lawfirm.websupport.ErrorPageController;
import tr.av.lawfirm.websupport.RequestSizeLimitFilter;
import tr.av.lawfirm.websupport.StrictJsonTypesConfig;

// WHY: excluded, or Spring Security would create a user of its own and print its password.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
@Import({ApiExceptionHandler.class, ErrorPageController.class, RequestSizeLimitFilter.class,
        StrictJsonTypesConfig.class})
public class StaffBffApplication {

    public static void main(String[] args) {
        SpringApplication.run(StaffBffApplication.class, args);
    }
}
