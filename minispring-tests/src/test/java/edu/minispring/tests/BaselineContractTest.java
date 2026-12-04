package edu.minispring.tests;

import edu.minispring.core.BeanAccessStats;
import edu.minispring.core.BeanFactory;
import edu.minispring.core.Component;
import edu.minispring.core.Destroy;
import edu.minispring.core.Init;
import edu.minispring.core.MiniApplicationContext;
import edu.minispring.core.Monitored;
import edu.minispring.core.Qualifier;
import edu.minispring.core.ScopeType;
import edu.minispring.core.TraceSink;
import edu.minispring.library.Book;
import edu.minispring.library.BookRepository;
import edu.minispring.library.BookStatus;
import edu.minispring.library.BorrowRecord;
import edu.minispring.library.BorrowRequest;
import edu.minispring.library.LibraryAssembly;
import edu.minispring.library.LibraryOperations;
import edu.minispring.library.NoticeChannel;
import edu.minispring.library.ReaderType;
import edu.minispring.venue.VenueAssembly;
import edu.minispring.venue.VenueOperations;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BaselineContractTest {
    @Test
    void reactorKeepsTheAgreedDependencyDirection() throws Exception {
        Path project = Path.of("").toAbsolutePath().getParent();
        Map<String, Set<String>> expected = Map.of(
                "minispring-core", Set.of(),
                "demo-venue", Set.of("minispring-core:compile"),
                "demo-library", Set.of("minispring-core:compile"),
                "minispring-tests", Set.of("minispring-core:test", "demo-venue:test", "demo-library:test"));

        var parser = DocumentBuilderFactory.newInstance();
        parser.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        var xpath = XPathFactory.newInstance().newXPath();
        Document parent = parser.newDocumentBuilder().parse(project.resolve("pom.xml").toFile());
        var inherited = (org.w3c.dom.NodeList) xpath.evaluate(
                "/project/dependencies/dependency", parent, XPathConstants.NODESET);
        assertEquals(0, inherited.getLength(), "The parent must not add inherited dependencies");

        for (var module : expected.entrySet()) {
            Document pom = parser.newDocumentBuilder().parse(project.resolve(module.getKey()).resolve("pom.xml").toFile());
            var dependencies = (org.w3c.dom.NodeList) xpath.evaluate(
                    "/project/dependencies/dependency", pom, XPathConstants.NODESET);
            Set<String> internal = new HashSet<>();
            for (int i = 0; i < dependencies.getLength(); i++) {
                var dependency = dependencies.item(i);
                String group = xpath.evaluate("groupId", dependency);
                String artifact = xpath.evaluate("artifactId", dependency);
                String scope = xpath.evaluate("scope", dependency);
                if ("edu.minispring".equals(group)) {
                    internal.add(artifact + ":" + (scope.isEmpty() ? "compile" : scope));
                } else {
                    assertEquals("test", scope, module.getKey() + " dependency " + artifact);
                }
            }
            assertEquals(module.getValue(), internal, module.getKey());
        }
    }

    @Test
    void coreExposesTheAgreedTypes() throws ReflectiveOperationException {
        assertTrue(AutoCloseable.class.isAssignableFrom(MiniApplicationContext.class));
        assertEquals(void.class, MiniApplicationContext.class
                .getMethod("register", String.class, Class.class, ScopeType.class).getReturnType());
        assertEquals(void.class, MiniApplicationContext.class.getMethod("scan", String.class).getReturnType());
        assertEquals(Object.class, BeanFactory.class.getMethod("getBean", Class.class).getReturnType());
        assertEquals(BeanAccessStats.class, MiniApplicationContext.class
                .getMethod("getBeanAccessStats").getReturnType());
        assertEquals(void.class, TraceSink.class
                .getMethod("recordElapsedNanos", long.class).getReturnType());
        assertArrayEquals(new ScopeType[]{ScopeType.SINGLETON, ScopeType.PROTOTYPE}, ScopeType.values());
    }

    @Test
    void annotationTargetsAreAvailableAtRuntime() throws ReflectiveOperationException {
        for (var annotation : List.of(Component.class, Qualifier.class, Init.class, Destroy.class, Monitored.class)) {
            assertEquals(RetentionPolicy.RUNTIME, annotation.getAnnotation(Retention.class).value());
        }
        assertArrayEquals(new ElementType[]{ElementType.TYPE}, Component.class.getAnnotation(Target.class).value());
        assertArrayEquals(new ElementType[]{ElementType.PARAMETER}, Qualifier.class.getAnnotation(Target.class).value());
        for (var annotation : List.of(Init.class, Destroy.class, Monitored.class)) {
            assertArrayEquals(new ElementType[]{ElementType.METHOD}, annotation.getAnnotation(Target.class).value());
        }
        assertEquals(String.class, Qualifier.class.getMethod("value").getReturnType());
    }

    @Test
    void demoAssemblyAndOperationsUseSharedContracts() throws ReflectiveOperationException {
        assertEquals(MiniApplicationContext.class, VenueAssembly.class
                .getMethod("createContext", TraceSink.class).getReturnType());
        assertEquals(String.class, VenueOperations.class
                .getMethod("reserve", String.class, String.class, String.class).getReturnType());
        assertEquals(MiniApplicationContext.class, LibraryAssembly.class
                .getMethod("createContext", NoticeChannel.class, TraceSink.class).getReturnType());
        assertEquals(BorrowRecord.class, LibraryOperations.class
                .getMethod("borrow", BorrowRequest.class).getReturnType());
        assertEquals(Book.class, BookRepository.class.getMethod("findById", String.class).getReturnType());
        assertEquals("BK-001", new BorrowRequest("reader-01", ReaderType.STUDENT, "BK-001").bookId());
        assertEquals(14, new BorrowRecord("reader-01", "BK-001", 14).loanDays());
        assertArrayEquals(new BookStatus[]{BookStatus.AVAILABLE, BookStatus.BORROWED, BookStatus.MAINTENANCE},
                BookStatus.values());
    }
}
