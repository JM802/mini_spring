package edu.minispring.core;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.PARAMETER) public @interface Qualifier {
    String value();

}
