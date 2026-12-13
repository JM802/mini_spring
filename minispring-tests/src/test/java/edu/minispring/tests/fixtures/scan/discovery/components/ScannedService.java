package edu.minispring.tests.fixtures.scan.discovery.components;

import edu.minispring.core.Component;
import edu.minispring.core.Init;
import edu.minispring.core.Monitored;

@Component
public class ScannedService implements ScannedOperation {
    private static int constructions;
    private final ScanDependency dependency;
    private int initializations;

    public ScannedService(ScanDependency dependency) {
        this.dependency = dependency;
        constructions++;
    }

    public static int constructionCount() {
        return constructions;
    }

    @Init
    public void initialize() {
        initializations++;
    }

    @Override
    public ScanDependency dependency() {
        return dependency;
    }

    @Override
    public int initializationCount() {
        return initializations;
    }

    @Override
    @Monitored
    public String execute() {
        return dependency.executeTarget();
    }
}
