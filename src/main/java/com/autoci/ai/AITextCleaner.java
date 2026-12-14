package com.autoci.ai;

/** Makes free text from an AI safe to show: no control characters, limited length. */
final class AITextCleaner {

    private AITextCleaner() {
    }

    /** Removes control characters, trims, and shortens to {@code max} characters. */
    static String clean(String value, int max) {
        if (value == null) {
            return "";
        }
        String text = value.replaceAll("\\p{Cntrl}", " ").strip();
        return text.length() <= max ? text : text.substring(0, max - 1).strip() + "…";
    }
}
