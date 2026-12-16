package com.corehr.hrms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.data.web.config.EnableSpringDataWebSupport;

import static org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO;

/**
 * Entry point of the modular monolith.
 *
 * <p>Each direct sub-package is a module (Spring Modulith): {@code platform}, {@code auth},
 * {@code employee}, and later {@code org}, {@code attendance}, {@code leave}, {@code performance},
 * {@code notification}. A module's top-level package is its public API; its {@code internal}
 * package is private to it. {@code ModularityTests} fails the build if that rule is broken.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
// Serialise Page<T> as a stable {content, page:{...}} JSON shape instead of Spring's internal PageImpl.
@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
public class HrmsApplication {

    public static void main(String[] args) {
        SpringApplication.run(HrmsApplication.class, args);
    }
}
