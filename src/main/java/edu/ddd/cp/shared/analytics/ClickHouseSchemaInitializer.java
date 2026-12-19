package edu.ddd.cp.shared.analytics;

import edu.ddd.cp.config.ClickHouseProperties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creates the ClickHouse table on startup. A failure (for example, ClickHouse is down)
 * must not prevent the operational part of the application from starting.
 */
@Component
public class ClickHouseSchemaInitializer implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(ClickHouseSchemaInitializer.class);

	private final ClickHouseGateway gateway;
	private final ClickHouseProperties properties;

	public ClickHouseSchemaInitializer(ClickHouseGateway gateway, ClickHouseProperties properties) {
		this.gateway = gateway;
		this.properties = properties;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (!properties.schemaInitializationEnabled()) {
			return;
		}
		try {
			gateway.ensureSchema();
			log.info("ClickHouse schema is ready");
		}
		catch (ClickHouseUnavailableException ex) {
			log.warn("ClickHouse schema initialization skipped: {}. The application keeps running; "
					+ "the report will be unavailable until ClickHouse is reachable.", ex.getMessage());
		}
	}

}
