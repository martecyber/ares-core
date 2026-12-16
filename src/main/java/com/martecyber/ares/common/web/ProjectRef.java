package com.martecyber.ares.common.web;

import java.lang.annotation.*;

/**
 * A {@code Long} project id resolved from the {@code {orgSlug}} and {@code {projectRef}} path
 * variables, where the reference is the project code without the organization prefix. Unknown and
 * inaccessible answer the same 404, as with {@link OrgRef}.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ProjectRef {
}
