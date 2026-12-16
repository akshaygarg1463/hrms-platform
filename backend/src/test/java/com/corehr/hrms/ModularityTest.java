package com.corehr.hrms;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Fails the build if a module reaches into another module's internal package
 * (for example, leave code using the employee repository directly) or if modules depend
 * on each other in a cycle. This keeps the monolith splittable into services later.
 */
class ModularityTest {

    @Test
    void moduleBoundariesAreRespected() {
        ApplicationModules modules = ApplicationModules.of(HrmsApplication.class);
        modules.forEach(System.out::println);
        modules.verify();
    }
}
