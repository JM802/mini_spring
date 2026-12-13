package edu.minispring.tests.fixtures.scan.discovery.components;

public interface ScannedOperation {
    ScanDependency dependency();

    int initializationCount();

    String execute();
}
