package com.bloodlink.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Repositories are declared as nested interfaces inside per-module holder classes
 * (e.g. AuthRepositories) to keep module surfaces small — that requires
 * considerNestedRepositories, which is off by default.
 */
@Configuration
@EnableJpaRepositories(basePackages = "com.bloodlink", considerNestedRepositories = true)
public class JpaConfig {
}
