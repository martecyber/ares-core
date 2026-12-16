package com.martecyber.ares.common.web;

import java.lang.annotation.*;

/**
 * A {@code Long} organization id resolved from the {@code {orgSlug}} path variable. An unknown slug
 * and an organization the caller cannot access both answer 404, so slugs (which name the customer)
 * cannot be probed.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OrgRef {
}
