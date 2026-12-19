package edu.ddd.cp;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Skeleton of the architecture fitness functions. Rules for layers, domain purity
 * and ports/adapters are added together with the corresponding production classes
 * in M1-M3; the slice-isolation rules below hold from M0 onward.
 */
@AnalyzeClasses(packages = "edu.ddd.cp", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureRulesTest {

	@ArchTest
	static final ArchRule layered_does_not_depend_on_hexagonal = noClasses()
		.that().resideInAPackage("edu.ddd.cp.layered..")
		.should().dependOnClassesThat().resideInAPackage("edu.ddd.cp.hexagonal..");

	@ArchTest
	static final ArchRule hexagonal_does_not_depend_on_layered = noClasses()
		.that().resideInAPackage("edu.ddd.cp.hexagonal..")
		.should().dependOnClassesThat().resideInAPackage("edu.ddd.cp.layered..");

	@ArchTest
	static final ArchRule shared_does_not_depend_on_architecture_slices = noClasses()
		.that().resideInAPackage("edu.ddd.cp.shared..")
		.should().dependOnClassesThat()
		.resideInAnyPackage("edu.ddd.cp.layered..", "edu.ddd.cp.hexagonal..");

	// Layered slice: web -> application -> infrastructure -> domain, application -> domain.

	@ArchTest
	static final ArchRule layered_web_does_not_access_infrastructure = noClasses()
		.that().resideInAPackage("edu.ddd.cp.layered.web..")
		.should().dependOnClassesThat().resideInAPackage("edu.ddd.cp.layered.infrastructure..");

	@ArchTest
	static final ArchRule layered_application_does_not_depend_on_web = noClasses()
		.that().resideInAPackage("edu.ddd.cp.layered.application..")
		.should().dependOnClassesThat().resideInAPackage("edu.ddd.cp.layered.web..");

	@ArchTest
	static final ArchRule layered_domain_does_not_depend_on_spring = noClasses()
		.that().resideInAPackage("edu.ddd.cp.layered.domain..")
		.should().dependOnClassesThat().resideInAPackage("org.springframework..");

	@ArchTest
	static final ArchRule layered_domain_does_not_depend_on_outer_layers = noClasses()
		.that().resideInAPackage("edu.ddd.cp.layered.domain..")
		.should().dependOnClassesThat()
		.resideInAnyPackage("edu.ddd.cp.layered.web..", "edu.ddd.cp.layered.application..",
				"edu.ddd.cp.layered.infrastructure..", "edu.ddd.cp.config..", "edu.ddd.cp.shared.analytics..",
				"edu.ddd.cp.shared.web..", "edu.ddd.cp.shared.ui..", "edu.ddd.cp.shared.demo..");

	@ArchTest
	static final ArchRule layered_infrastructure_does_not_depend_on_web_or_application = noClasses()
		.that().resideInAPackage("edu.ddd.cp.layered.infrastructure..")
		.should().dependOnClassesThat()
		.resideInAnyPackage("edu.ddd.cp.layered.web..", "edu.ddd.cp.layered.application..");

	// Hexagonal slice: domain is pure Java; application depends on ports, not adapters.

	@ArchTest
	static final ArchRule hexagonal_domain_is_pure_java = noClasses()
		.that().resideInAPackage("edu.ddd.cp.hexagonal..domain..")
		.should().dependOnClassesThat()
		.resideInAnyPackage("org.springframework..", "jakarta.persistence..", "jakarta.validation..",
				"edu.ddd.cp.hexagonal..application..", "edu.ddd.cp.hexagonal..adapter..");

	@ArchTest
	static final ArchRule hexagonal_domain_does_not_depend_on_infrastructure_helpers = noClasses()
		.that().resideInAPackage("edu.ddd.cp.hexagonal..domain..")
		.should().dependOnClassesThat()
		.resideInAnyPackage("edu.ddd.cp.config..", "edu.ddd.cp.shared.analytics..", "edu.ddd.cp.shared.web..",
				"edu.ddd.cp.shared.ui..", "edu.ddd.cp.shared.demo..", "edu.ddd.cp.layered..");

	@ArchTest
	static final ArchRule hexagonal_application_does_not_depend_on_infrastructure_helpers = noClasses()
		.that().resideInAPackage("edu.ddd.cp.hexagonal..application..")
		.should().dependOnClassesThat()
		.resideInAnyPackage("edu.ddd.cp.config..", "edu.ddd.cp.shared.analytics..", "edu.ddd.cp.shared.web..",
				"edu.ddd.cp.shared.ui..", "edu.ddd.cp.shared.demo..", "edu.ddd.cp.layered..");

	@ArchTest
	static final ArchRule hexagonal_application_does_not_depend_on_adapters = noClasses()
		.that().resideInAPackage("edu.ddd.cp.hexagonal..application..")
		.should().dependOnClassesThat().resideInAPackage("edu.ddd.cp.hexagonal..adapter..");

	@ArchTest
	static final ArchRule inbound_adapters_do_not_depend_on_outbound_adapters = noClasses()
		.that().resideInAPackage("edu.ddd.cp.hexagonal..adapter.in..")
		.should().dependOnClassesThat().resideInAPackage("edu.ddd.cp.hexagonal..adapter.out..");

	@ArchTest
	static final ArchRule outbound_adapters_do_not_depend_on_inbound_adapters = noClasses()
		.that().resideInAPackage("edu.ddd.cp.hexagonal..adapter.out..")
		.should().dependOnClassesThat().resideInAPackage("edu.ddd.cp.hexagonal..adapter.in..");

}
