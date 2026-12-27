package tr.av.lawfirm.contactservice.common;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.convert.DefaultMongoTypeMapper;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;

// WHY: no _class type hint: there are no polymorphic documents, and Java class names do not belong in the firm's data.
@Configuration(proxyBeanMethods = false)
public class MongoConfig {

    @Bean
    static BeanPostProcessor noTypeHintInMongoDocuments() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof MappingMongoConverter converter) {
                    converter.setTypeMapper(new DefaultMongoTypeMapper(null));
                }
                return bean;
            }
        };
    }
}
