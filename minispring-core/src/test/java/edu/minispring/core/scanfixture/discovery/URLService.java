package edu.minispring.core.scanfixture.discovery;

import edu.minispring.core.Component;

@Component
public class URLService {
    static {
        Probe.initialized++;
    }

    public URLService() {
        Probe.constructed++;
    }
}
