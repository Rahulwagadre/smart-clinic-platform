package com.smartclinic;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;

/** Modules may only share events. This keeps them ready to become separate services. */
@AnalyzeClasses(packages = "com.smartclinic", importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleBoundaryTest {

    @ArchTest
    static final ArchRule identityIsUsedOnlyThroughEvents = onlyEventsLeave("identity");
    @ArchTest
    static final ArchRule schedulingIsUsedOnlyThroughEvents = onlyEventsLeave("scheduling");
    @ArchTest
    static final ArchRule patientIsUsedOnlyThroughEvents = onlyEventsLeave("patient");
    @ArchTest
    static final ArchRule billingIsUsedOnlyThroughEvents = onlyEventsLeave("billing");
    @ArchTest
    static final ArchRule notificationIsUsedOnlyThroughEvents = onlyEventsLeave("notification");

    private static ArchRule onlyEventsLeave(String module) {
        String all = "com.smartclinic." + module + "..";
        return noClasses().that().resideOutsideOfPackage(all)
                .should().dependOnClassesThat(resideInAnyPackage(all)
                        .and(not(resideInAPackage("com.smartclinic." + module + ".event.."))));
    }
}
