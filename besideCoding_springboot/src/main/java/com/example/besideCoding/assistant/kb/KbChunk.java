package com.example.besideCoding.assistant.kb;

/**
 * A retrievable slice of the site help documentation, split on "##" headings.
 *
 * @param document human readable document name, e.g. "Profile"
 * @param section  heading of this slice
 * @param body     markdown body without the heading
 */
public record KbChunk(String document, String section, String body) {

    /** Stable identifier used by the vector store and the retrieval evaluation set. */
    public String id() {
        return document + "#" + section;
    }

    public String render() {
        return "### " + document + " - " + section + "\n" + body.trim();
    }

    /** Text that is embedded for dense retrieval. */
    public String embeddingText() {
        return document + " - " + section + "\n" + body.trim();
    }
}
