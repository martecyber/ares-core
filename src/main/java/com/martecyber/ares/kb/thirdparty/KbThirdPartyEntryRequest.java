package com.martecyber.ares.kb.thirdparty;

/** A third-party pattern as a caller writes it. */
public record KbThirdPartyEntryRequest(String kind, String value, String category, String notes, Boolean enabled) {

    KbThirdPartyEntry toEntry() {
        KbThirdPartyEntry entry = new KbThirdPartyEntry();
        entry.setKind(kind);
        entry.setValue(value);
        if (category != null) entry.setCategory(category);
        entry.setNotes(notes);
        if (enabled != null) entry.setEnabled(enabled);
        return entry;
    }
}
