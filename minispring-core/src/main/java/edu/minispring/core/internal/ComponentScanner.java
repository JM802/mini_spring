package edu.minispring.core.internal;

import edu.minispring.core.Component;
import edu.minispring.core.ScopeType;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.lang.model.SourceVersion;

public final class ComponentScanner {
    private ComponentScanner() {}

    public static void scan(String basePackage, BeanDefinitionRegistry registry) {
        if (basePackage == null || !SourceVersion.isName(basePackage, SourceVersion.RELEASE_21)) {
            throw new IllegalArgumentException("Invalid package: " + basePackage);
        }
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        if (loader == null) loader = ComponentScanner.class.getClassLoader();

        List<BeanDefinition> found;
        try {
            found = discover(basePackage, loader);
        } catch (IOException | UncheckedIOException | URISyntaxException | ClassNotFoundException | LinkageError e) {
            throw new IllegalStateException("Failed to scan package " + basePackage, e);
        }
        registry.registerAll(found);
    }

    private static List<BeanDefinition> discover(String basePackage, ClassLoader loader)
            throws IOException, URISyntaxException, ClassNotFoundException {
        TreeSet<String> names = new TreeSet<>();
        Enumeration<URL> resources = loader.getResources(basePackage.replace('.', '/'));
        while (resources.hasMoreElements()) {
            URL resource = resources.nextElement();
            if (!resource.getProtocol().equals("file")) continue;
            Path root = Paths.get(resource.toURI());
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile).forEach(path -> addClassName(names, basePackage, root, path));
            }
        }

        List<BeanDefinition> found = new ArrayList<>();
        for (String name : names) {
            Class<?> type = Class.forName(name, false, loader);
            int modifiers = type.getModifiers();
            if (type.getDeclaredAnnotation(Component.class) != null && !type.isInterface()
                    && !type.isAnnotation() && !type.isEnum() && !Modifier.isAbstract(modifiers)
                    && type.getConstructors().length > 0) {
                found.add(new BeanDefinition(beanName(type.getSimpleName()), type, ScopeType.SINGLETON));
            }
        }
        return found;
    }

    private static void addClassName(TreeSet<String> names, String basePackage, Path root, Path path) {
        String relative = root.relativize(path).toString().replace('\\', '.').replace('/', '.');
        if (relative.endsWith(".class") && !relative.endsWith("package-info.class")
                && !relative.endsWith("module-info.class")) {
            names.add(basePackage + "." + relative.substring(0, relative.length() - 6));
        }
    }

    private static String beanName(String name) {
        int first = name.codePointAt(0);
        return new String(Character.toChars(Character.toLowerCase(first)))
                + name.substring(Character.charCount(first));
    }
}
