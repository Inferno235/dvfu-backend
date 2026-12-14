package app.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.EnumFeature;

@Configuration
public class JacksonConfig {

    @Bean
    public JsonMapperBuilderCustomizer strictJson() {

        return builder -> builder

                .enable(
                        StreamReadFeature.STRICT_DUPLICATE_DETECTION
                )

                .enable(
                        DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES
                )

                .enable(
                        DeserializationFeature.FAIL_ON_TRAILING_TOKENS
                )

                .enable(
                        EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS
                )

                .disable(
                        DeserializationFeature.ACCEPT_FLOAT_AS_INT
                )

                .disable(
                        MapperFeature.ALLOW_COERCION_OF_SCALARS
                );
    }
}