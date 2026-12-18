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
    private ComponentScanner() {
    } // 不允许new扫描器对象，整个都是静态函数直接调用，不需要对象

    // 扫描的数据包名(根目录)，扫描结果注册到哪个注册中心
    public static void scan(String basePackage, BeanDefinitionRegistry registry) {
        if (basePackage == null || !SourceVersion.isName(basePackage, SourceVersion.RELEASE_21)) {
            throw new IllegalArgumentException("Invalid package: " + basePackage);
        } // 包名是否合法，符合java规范 edu.minispring
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        if (loader == null)
            loader = ComponentScanner.class.getClassLoader();// 获取类加载器，寻找和加载类

        List<BeanDefinition> found;
        try {
            found = discover(basePackage, loader);// 扫描basepackage下的definition
        } catch (IOException | UncheckedIOException | URISyntaxException | ClassNotFoundException | LinkageError e) {
            throw new IllegalStateException("Failed to scan package " + basePackage, e);
        }
        registry.registerAll(found);// 自动注册
    }

    private static List<BeanDefinition> discover(String basePackage, ClassLoader loader)
            throws IOException, URISyntaxException, ClassNotFoundException {
        TreeSet<String> names = new TreeSet<>();// 自动去重
        Enumeration<URL> resources = loader.getResources(basePackage.replace('.', '/'));// 获取目录地址路径
        while (resources.hasMoreElements()) {
            URL resource = resources.nextElement();
            if (!resource.getProtocol().equals("file"))
                continue;
            Path root = Paths.get(resource.toURI());// 获取资源的文件系统路径
            try (Stream<Path> paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile).forEach(path -> addClassName(names, basePackage, root, path)); // 递归遍历目录和子目录，加入所有完整类名(edu.example.service.UserService)，基础包名，根目录,文件路径
            }
        }
        // 通过前面递归扫描得到class names集合，反射判断
        List<BeanDefinition> found = new ArrayList<>();
        for (String name : names) {
            Class<?> type = Class.forName(name, false, loader);// 反射获取name对应的类对象，不初始化
            int modifiers = type.getModifiers();
            // 是否有component注解，注意只扫描public的构造器，public构造器为1在创建bean检查
            if (type.getDeclaredAnnotation(Component.class) != null && !type.isInterface()
                    && !type.isAnnotation() && !type.isEnum() && !Modifier.isAbstract(modifiers)
                    && type.getConstructors().length > 0) {
                found.add(new BeanDefinition(beanName(type.getSimpleName()), type, ScopeType.SINGLETON));
                // 类的name，具体class type，单例模式
            }
        }
        return found;
    }

    private static void addClassName(TreeSet<String> names, String basePackage, Path root, Path path) {
        String relative = root.relativize(path).toString().replace('\\', '.').replace('/', '.');// 比如impl.UserService.class
        // 过滤特殊的package-info.class module-info.class
        if (relative.endsWith(".class") && !relative.endsWith("package-info.class")
                && !relative.endsWith("module-info.class")) {
            names.add(basePackage + "." + relative.substring(0, relative.length() - 6));// substring主要是删掉.class后缀，拼接基础包名，比如edu.example.impl.UserService
        }
    }

    // 第一个名字小写
    private static String beanName(String name) {
        int first = name.codePointAt(0);
        return new String(Character.toChars(Character.toLowerCase(first)))
                + name.substring(Character.charCount(first));
    }
}
