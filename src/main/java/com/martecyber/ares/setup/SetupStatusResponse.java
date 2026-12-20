package com.martecyber.ares.setup;

import java.util.List;

/**
 * Public answer to "does this instance still need its first-run setup?". The suggested values
 * pre-fill the wizard; they are not stored until the setup is completed. Warnings are
 * deployment problems the wizard cannot fix (they are set at boot), shown for information.
 */
public record SetupStatusResponse(boolean needsSetup, String suggestedTimezone, String suggestedPublicUrl,
                                  List<String> warnings) {}
