package edu.minispring.tests.fixtures.scan.discovery.components;

import edu.minispring.core.Component;
import edu.minispring.core.TraceSink;

@Component
public class ScanDependency {
    private TraceSink trace = entry -> {};

    public void observeCallsWith(TraceSink trace) {
        this.trace = trace;
    }

    public String executeTarget() {
        trace.record("target");
        return "scan-ready";
    }
}
