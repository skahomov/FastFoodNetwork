package edu.ddd.cp;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles({"test", "demo"})
@Import(TestcontainersConfiguration.class)
class DemoProfileIT {

	@Autowired
	private JdbcClient jdbcClient;

	@Test
	void demoProfileCreatesOpeningStockAndOneLowStockAlert() {
		assertThat(count("stock_batches")).isEqualTo(5);
		assertThat(count("stock_movements")).isEqualTo(5);
		assertThat(count("stock_alerts")).isEqualTo(1);
		assertThat(jdbcClient.sql("SELECT count(*) FROM stock_alerts WHERE status = 'OPEN'")
			.query(Integer.class)
			.single()).isEqualTo(1);
		assertThat(jdbcClient.sql("SELECT min(stock_version) FROM products")
			.query(Integer.class)
			.single()).isEqualTo(1);
	}

	private int count(String table) {
		Integer value = jdbcClient.sql("SELECT count(*) FROM " + table).query(Integer.class).single();
		return value != null ? value : 0;
	}

}
