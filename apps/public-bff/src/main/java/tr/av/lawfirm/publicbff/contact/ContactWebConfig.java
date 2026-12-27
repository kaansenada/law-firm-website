package tr.av.lawfirm.publicbff.contact;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tr.av.lawfirm.publicbff.common.properties.ContactProperties;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ContactProperties.class)
public class ContactWebConfig implements WebMvcConfigurer {

    static final String PATH = "/api/v1/contact-requests";

    private final ContactRateLimiter limiter;

    public ContactWebConfig(ContactProperties properties) {
        this.limiter = new ContactRateLimiter(properties.rateLimitSpec());
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ContactRateLimitInterceptor(limiter)).addPathPatterns(PATH);
    }
}
