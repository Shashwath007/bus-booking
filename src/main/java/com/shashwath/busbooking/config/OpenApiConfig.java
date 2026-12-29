package com.shashwath.busbooking.config;

import com.shashwath.busbooking.dto.ApiError;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.SpecVersion;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI busBookingApi() {
        return new OpenAPI().info(new Info()
                .title("Bus Booking API")
                .version("1.0")
                .description("Search trips, hold a seat for a few minutes, book it, cancel it and list bookings."));
    }

    // In one place, so that a new endpoint cannot forget it. No controller method returns ApiError,
    // so its schema has to be added here as well.
    @Bean
    public OpenApiCustomizer errorResponses() {
        return openApi -> {
            ModelConverters.getInstance(openApi.getSpecVersion() == SpecVersion.V31)
                    .readAll(ApiError.class)
                    .forEach(openApi::schema);
            openApi.getPaths().values().stream()
                    .flatMap(path -> path.readOperations().stream())
                    .forEach(operation -> operation.getResponses().addApiResponse("default", anyError()));
        };
    }

    private static ApiResponse anyError() {
        return new ApiResponse()
                .description("Any error")
                .content(new Content().addMediaType(
                        "application/json", new MediaType().schema(new Schema<>().$ref("ApiError"))));
    }
}
