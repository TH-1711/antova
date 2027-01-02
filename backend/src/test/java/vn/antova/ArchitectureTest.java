package vn.antova;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.persistence.BaseRepo;

/**
 * Luật kiến trúc. Test đỏ nghĩa là mã sai, không phải luật sai: sửa mã, đừng nới luật.
 * Giải thích và mẫu đúng: .agent/skills/api-design/SKILL.md
 */
@AnalyzeClasses(packages = "vn.antova", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT = "vn.antova.";

    // ---- 1. controller -> service -> logic -> repo ----

    @ArchTest
    static final ArchRule controllerChiGoiService = noClasses().that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAnyPackage("..logic..", "..repo..", "..entity..", "..job..")
            .because("controller chỉ gọi service và chỉ trả DTO, không trả entity");

    @ArchTest
    static final ArchRule serviceChiGoiLogic = noClasses().that().resideInAPackage("..service..")
            .should().dependOnClassesThat().resideInAnyPackage("..repo..", "..controller..", "..job..")
            .because("service điều phối qua logic, không chạm repo");

    @ArchTest
    static final ArchRule logicKhongGoiNguoc = noClasses().that().resideInAPackage("..logic..")
            .should().dependOnClassesThat().resideInAnyPackage("..service..", "..controller..", "..job..")
            .because("logic là lớp dưới của service");

    @ArchTest
    static final ArchRule chiLogicGoiRepo = classes().that().resideInAPackage("..repo..")
            .should().onlyHaveDependentClassesThat().resideInAnyPackage("..logic..", "..repo..");

    @ArchTest
    static final ArchRule truyCapDatabaseChiQuaRepo = noClasses().that().resideOutsideOfPackage("..repo..")
            .should().dependOnClassesThat().haveFullyQualifiedName("jakarta.persistence.EntityManager")
            .orShould().dependOnClassesThat().resideInAnyPackage("org.springframework.jdbc..", "java.sql..")
            .because("mọi câu truy vấn nằm trong repo");

    // ---- 2. @Transactional ----

    @ArchTest
    static final ArchRule serviceMoTransaction = classes().that().resideInAPackage("..service..")
            .should().beAnnotatedWith(Transactional.class);

    @ArchTest
    static final ArchRule logicVaRepoPhaiMandatory = classes().that().resideInAnyPackage("..logic..", "..repo..")
            .should(new ArchCondition<>("có @Transactional(propagation = MANDATORY)") {
                @Override
                public void check(JavaClass c, ConditionEvents events) {
                    boolean ok = c.tryGetAnnotationOfType(Transactional.class)
                            .map(t -> t.propagation() == Propagation.MANDATORY).orElse(false);
                    events.add(new SimpleConditionEvent(c, ok, c.getName() + " phải có MANDATORY"));
                }
            });

    @ArchTest
    static final ArchRule controllerVaJobKhongTransaction = noClasses()
            .that().resideInAnyPackage("..controller..", "..job..")
            .should().beAnnotatedWith(Transactional.class)
            .because("job chờ AI hàng chục giây, không được giữ kết nối database");

    @ArchTest
    static final ArchRule hamControllerVaJobKhongTransaction = methods()
            .that().areDeclaredInClassesThat().resideInAnyPackage("..controller..", "..job..")
            .should().notBeAnnotatedWith(Transactional.class);

    // ---- 3. Ranh giới module ----

    @ArchTest
    static final ArchRule quaModuleKhacPhaiQuaService = classes().that().resideInAPackage("vn.antova.*..")
            .should(new ArchCondition<>("chỉ dùng service và dto của module khác") {
                @Override
                public void check(JavaClass c, ConditionEvents events) {
                    c.getDirectDependenciesFromSelf().forEach(d -> {
                        var target = d.getTargetClass();
                        var from = moduleOf(c);
                        var to = moduleOf(target);
                        if (to.isEmpty() || to.equals("common") || to.equals(from)) {
                            return;
                        }
                        boolean ok = !from.equals("common")
                                && (layerOf(target).equals("dto")
                                    || layerOf(target).equals("service") && layerOf(c).equals("service"));
                        if (!ok) {
                            events.add(SimpleConditionEvent.violated(c, d.getDescription()));
                        }
                    });
                }
            });

    @ArchTest
    static final ArchRule moduleKhongGoiVongTron =
            slices().matching("vn.antova.(*)..").should().beFreeOfCycles();

    // ---- 4. Gọi AI ----

    @ArchTest
    static final ArchRule chiJobGoiAi = noClasses()
            .that().resideOutsideOfPackages("..job..", "..controller..", "vn.antova.common.ai..")
            .should().dependOnClassesThat().resideInAPackage("vn.antova.common.ai..")
            .because("FastAPI chỉ được gọi từ controller hoặc job, là hai lớp không mở transaction");

    @ArchTest
    static final ArchRule chiAiClientGoiHttp = noClasses().that().resideOutsideOfPackage("vn.antova.common.ai..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.web.client..", "java.net.http..");

    @ArchTest
    static final ArchRule jobPhaiChayNen = methods().that().areDeclaredInClassesThat().resideInAPackage("..job..")
            .and().arePublic().should().beAnnotatedWith(Async.class);

    // ---- 5. Tên và vị trí ----

    @ArchTest
    static final ArchRule tenController = classes().that().resideInAPackage("..controller..")
            .should().haveSimpleNameEndingWith("Controller").andShould().beAnnotatedWith(RestController.class);

    @ArchTest
    static final ArchRule tenService = classes().that().resideInAPackage("..service..")
            .should().haveSimpleNameEndingWith("Service").andShould().beAnnotatedWith(Service.class);

    @ArchTest
    static final ArchRule tenLogic = classes().that().resideInAPackage("..logic..")
            .should().haveSimpleNameEndingWith("Logic").andShould().beAnnotatedWith(Component.class);

    @ArchTest
    static final ArchRule tenRepo = classes().that().resideInAPackage("..repo..")
            .should().haveSimpleNameEndingWith("Repo").andShould().beAssignableTo(BaseRepo.class);

    @ArchTest
    static final ArchRule tenJob = classes().that().resideInAPackage("..job..")
            .should().haveSimpleNameEndingWith("Job");

    @ArchTest
    static final ArchRule dungCho = classes().that().areAnnotatedWith(RestController.class)
            .should().resideInAPackage("..controller..");

    @ArchTest
    static final ArchRule serviceDungCho = classes().that().areAnnotatedWith(Service.class)
            .should().resideInAPackage("..service..");

    @ArchTest
    static final ArchRule moduleChiCoLopQuyDinh = classes()
            .that().resideInAnyPackage(
                    "vn.antova.account..", "vn.antova.company..", "vn.antova.forecast..",
                    "vn.antova.aihub..", "vn.antova.riskradar..", "vn.antova.agents..")
            .and().doNotHaveSimpleName("package-info")
            .should().resideInAnyPackage(
                    "..controller..", "..service..", "..logic..", "..repo..", "..entity..", "..dto..", "..job..");

    private static String moduleOf(JavaClass c) {
        return segment(c, 0);
    }

    private static String layerOf(JavaClass c) {
        return segment(c, 1);
    }

    private static String segment(JavaClass c, int index) {
        if (!c.getPackageName().startsWith(ROOT)) {
            return "";
        }
        var parts = c.getPackageName().substring(ROOT.length()).split("\\.");
        return index < parts.length ? parts[index] : "";
    }
}
