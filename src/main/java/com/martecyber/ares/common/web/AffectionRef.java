package com.martecyber.ares.common.web;

import java.lang.annotation.*;

/** An affection id resolved from {@code {affectionRef}}: its number within the finding in the path. */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AffectionRef {}
