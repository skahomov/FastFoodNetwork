package edu.ddd.cp.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables the outbox relay schedule only when analytics relay is on. Integration
 * tests disable the scheduler and invoke the relay explicitly.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(prefix = "app.analytics", name = "relay-enabled", havingValue = "true",
		matchIfMissing = true)
public class SchedulingConfig {

}
