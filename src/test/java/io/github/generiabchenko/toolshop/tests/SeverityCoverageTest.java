package io.github.generiabchenko.toolshop.tests;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.params.ParameterizedTest;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The quality gate (allurerc.mjs) only blocks on BLOCKER and CRITICAL tests. A test without
 * {@code @Severity} is reported as NORMAL and could never block the build, so every test
 * method must state its severity explicitly. Needs no server.
 */
@Epic("Toolshop API")
@Feature("Test suite")
@Story("Severity")
class SeverityCoverageTest {

    private static final List<Class<? extends Annotation>> TEST_ANNOTATIONS = List.of(
        Test.class, ParameterizedTest.class, TestFactory.class, TestTemplate.class);

    @Test
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Every test method has an explicit @Severity")
    void everyTestHasSeverity() throws IOException, URISyntaxException {
        Path root = Path.of(SeverityCoverageTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        String pkg = SeverityCoverageTest.class.getPackageName();

        List<String> missing;
        try (Stream<Path> files = Files.walk(root.resolve(pkg.replace('.', '/')))) {
            missing = files
                .map(root::relativize)
                .map(Path::toString)
                .filter(name -> name.endsWith(".class"))
                .map(name -> name.substring(0, name.length() - ".class".length()).replace('/', '.').replace('\\', '.'))
                .map(SeverityCoverageTest::load)
                .flatMap(type -> Stream.of(type.getDeclaredMethods()))
                .filter(SeverityCoverageTest::isTest)
                .filter(method -> !method.isAnnotationPresent(Severity.class))
                .map(method -> method.getDeclaringClass().getSimpleName() + "." + method.getName())
                .sorted()
                .toList();
        }

        assertThat(missing).as("test methods without @Severity").isEmpty();
    }

    private static boolean isTest(Method method) {
        return TEST_ANNOTATIONS.stream().anyMatch(method::isAnnotationPresent);
    }

    private static Class<?> load(String className) {
        try {
            return Class.forName(className, false, SeverityCoverageTest.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
