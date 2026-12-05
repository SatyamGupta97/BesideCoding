package com.example.besideCoding.assistant.kb;

/** Loads the real help corpus from the classpath for tests outside this package. */
public final class KnowledgeBaseTestSupport {

    private KnowledgeBaseTestSupport() {
    }

    public static KnowledgeBase loaded() {
        KnowledgeBase knowledgeBase = new KnowledgeBase();
        knowledgeBase.load();
        return knowledgeBase;
    }
}
