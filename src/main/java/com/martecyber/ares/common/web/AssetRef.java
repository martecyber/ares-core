package com.martecyber.ares.common.web;

import java.lang.annotation.*;

/** An asset id resolved from an asset reference (code without the organization prefix). */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AssetRef {
    /** Name of the path variable, for paths with more than one asset. */
    String value() default "assetRef";
}
