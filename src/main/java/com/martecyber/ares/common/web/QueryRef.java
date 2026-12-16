package com.martecyber.ares.common.web;

import java.lang.annotation.*;

/**
 * A query parameter that names something by code and reaches the controller as its id (or ids, for a
 * list parameter, repeating the query parameter). Codes are complete ones: a query has no parent path
 * to shorten them against. Unknown and inaccessible codes answer 404.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface QueryRef {
    Kind value();

    /** Query parameter name, when it is not the kind's own. */
    String name() default "";

    boolean required() default false;

    /** The code is a path variable, not a query parameter: for links between two resources. */
    boolean path() default false;

    enum Kind {
        ORGANIZATION("organization", "Organization code"),
        PROJECT("project", "Project code"),
        ASSET("asset", "Asset code"),
        FINDING("finding", "Finding code");

        public final String parameter;
        public final String description;

        Kind(String parameter, String description) {
            this.parameter = parameter;
            this.description = description;
        }
    }
}
