package tr.av.lawfirm.websupport;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.type.LogicalType;

// WHY: the contracts give exact types, but Jackson would read "true" or 1 as a boolean and a number as text.
@Configuration(proxyBeanMethods = false)
public class StrictJsonTypesConfig {

    @Bean
    JsonMapperBuilderCustomizer strictJsonTypes() {
        // WHY: the feature does not cover a number or a boolean read as text, so that needs its own rule.
        return builder -> builder
                .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
                .withCoercionConfig(LogicalType.Textual, text -> text
                        .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                        .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                        .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail));
    }
}
