package tr.av.lawfirm.publicbff;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Import;
import tr.av.lawfirm.websupport.ApiExceptionHandler;
import tr.av.lawfirm.websupport.ClockConfig;
import tr.av.lawfirm.websupport.ErrorPageController;
import tr.av.lawfirm.websupport.RequestSizeLimitFilter;
import tr.av.lawfirm.websupport.StrictJsonTypesConfig;

@SpringBootApplication
@ConfigurationPropertiesScan
@Import({ApiExceptionHandler.class, ErrorPageController.class, ClockConfig.class, RequestSizeLimitFilter.class,
        StrictJsonTypesConfig.class})
public class BffApplication {

    public static void main(String[] args) {
        SpringApplication.run(BffApplication.class, args);
    }
}
