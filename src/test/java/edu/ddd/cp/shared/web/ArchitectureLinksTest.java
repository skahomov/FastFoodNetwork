package edu.ddd.cp.shared.web;

import org.junit.jupiter.api.Test;

import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ArchitectureLinksTest {

	private final ArchitectureLinks links = new ArchitectureLinks();

	@Test
	void switchesLayeredSectionToHexagonalKeepingPathAndQuery() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/layered/inventory");
		request.setQueryString("from=2026-01-01&to=2026-01-31");

		assertThat(links.switchUrl(Architecture.LAYERED, request))
			.isEqualTo("/hexagonal/inventory?from=2026-01-01&to=2026-01-31");
	}

	@Test
	void switchesHexagonalRootToLayeredRootWithoutQuery() {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/hexagonal");

		assertThat(links.switchUrl(Architecture.HEXAGONAL, request)).isEqualTo("/layered");
	}

	@Test
	void detectsArchitectureFromRequestPath() {
		assertThat(Architecture.fromPath("/layered/orders")).contains(Architecture.LAYERED);
		assertThat(Architecture.fromPath("/hexagonal")).contains(Architecture.HEXAGONAL);
		assertThat(Architecture.fromPath("/report/completed-orders")).isEmpty();
		assertThat(Architecture.fromPath("/layeredness")).isEmpty();
	}

}
