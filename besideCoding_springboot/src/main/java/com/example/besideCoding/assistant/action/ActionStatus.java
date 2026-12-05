package com.example.besideCoding.assistant.action;

/**
 * Lifecycle of an action the assistant proposed.
 *
 * <pre>
 * PENDING --approve--> EXECUTING --> EXECUTED
 *    |                     \--------> FAILED
 *    +--reject--> REJECTED
 *    +--timeout-> (treated as expired; can no longer be approved)
 * </pre>
 */
public enum ActionStatus {
    PENDING,
    EXECUTING,
    EXECUTED,
    FAILED,
    REJECTED
}
