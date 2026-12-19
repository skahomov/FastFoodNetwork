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

}
