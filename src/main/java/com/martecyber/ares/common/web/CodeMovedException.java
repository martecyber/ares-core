package com.martecyber.ares.common.web;

/** The path names a code its resource no longer has; {@code location} is where it is now. */
public class CodeMovedException extends RuntimeException {
    private final String location;

    public CodeMovedException(String location) {
        super("Moved to " + location);
        this.location = location;
    }

    public String getLocation() { return location; }
}
