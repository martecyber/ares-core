package com.martecyber.ares.common.web;

import java.lang.annotation.*;

/** A finding id resolved from {@code {findingRef}}: its code without the project code. A code the
 * finding used to have answers 308 to the current one. */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface FindingRef {}
